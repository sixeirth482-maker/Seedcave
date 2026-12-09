package com.seedcave;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Holds the last scan. Stores only the EXPOSED faces of open cells (the walls),
 * not the open space itself, so the overlay coats the blocks around a cavity.
 *
 * Singleplayer: scan runs on the integrated server thread.
 * Realms / multiplayer: scan runs on a private background thread using a
 * DensityFunction built from the seed (never shares state with the game).
 */
public final class CaveScanCache {
	public static final CaveScanCache INSTANCE = new CaveScanCache();

	private static final ExecutorService CLIENT_SCAN = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "seedcave-scan");
		t.setDaemon(true);
		return t;
	});

	/** Each entry is one quad: 4 corners x (x,y,z) = 12 doubles. */
	private final List<double[]> faces = new ArrayList<>();
	private int cellCount;
	private volatile boolean busy;
	private volatile boolean loadingDensity;
	private volatile DensityFunction clientDensity;
	private volatile long clientDensitySeed = Long.MIN_VALUE;
	private volatile String lastError = "";
	private long lastSeed;
	private int lastPx, lastPz, lastPy;
	private int tickCounter;

	private CaveScanCache() {}

	public synchronized List<double[]> faces() {
		return faces;
	}

	public synchronized int size() {
		return cellCount;
	}

	public String lastError() {
		return lastError;
	}

	public void tick(BlockPos playerPos) {
		if (!SeedCaveConfig.enabled) {
			synchronized (this) {
				faces.clear();
				cellCount = 0;
			}
			return;
		}
		tickCounter++;
		if (tickCounter % Math.max(1, SeedCaveConfig.rescanTicks) != 0) {
			return;
		}
		int px = playerPos.getX();
		int py = playerPos.getY();
		int pz = playerPos.getZ();
		if (SeedCaveConfig.seed == lastSeed
				&& Math.abs(px - lastPx) < 8
				&& Math.abs(pz - lastPz) < 8
				&& Math.abs(py - lastPy) < 8
				&& !faces.isEmpty()) {
			return;
		}
		rescan(px, py, pz);
	}

	public void rescan(int px, int py, int pz) {
		MinecraftServer server = WorldDensity.singleplayerServer();
		if (server != null) {
			if (busy) return;
			busy = true;
			server.execute(() -> {
				try {
					DensityFunction fd = WorldDensity.finalDensity(server);
					if (fd != null) scan(fd, px, py, pz);
				} catch (Throwable t) {
					lastError = String.valueOf(t);
				} finally {
					busy = false;
				}
			});
			return;
		}

		// Realms / multiplayer path
		long seed = SeedCaveConfig.seed;
		if (clientDensity == null || clientDensitySeed != seed) {
			if (loadingDensity) return;
			loadingDensity = true;
			ResourceManager rm = Minecraft.getInstance().getResourceManager();
			CLIENT_SCAN.submit(() -> {
				try {
					clientDensity = WorldDensity.finalDensityFromSeed(rm, seed);
					clientDensitySeed = seed;
					lastError = "";
				} catch (Throwable t) {
					lastError = String.valueOf(t);
				} finally {
					loadingDensity = false;
				}
			});
			return;
		}
		if (busy) return;
		busy = true;
		DensityFunction fd = clientDensity;
		CLIENT_SCAN.submit(() -> {
			try {
				scan(fd, px, py, pz);
			} catch (Throwable t) {
				lastError = String.valueOf(t);
			} finally {
				busy = false;
			}
		});
	}

	private void scan(DensityFunction fd, int px, int py, int pz) {
		int step = Math.max(1, SeedCaveConfig.step);
		int radius = Math.max(1, SeedCaveConfig.chunkRadius) * 16;
		int minY = SeedCaveConfig.minY;
		int maxY = SeedCaveConfig.maxY;

		int xStart = Math.floorDiv(px - radius, step) * step;
		int xEnd = px + radius;
		int zStart = Math.floorDiv(pz - radius, step) * step;
		int zEnd = pz + radius;
		int yStart = Math.floorDiv(minY, step) * step;

		// 1) Sample every grid point once
		Set<Long> open = new HashSet<>();
		List<int[]> cells = new ArrayList<>();
		for (int x = xStart; x <= xEnd; x += step) {
			for (int z = zStart; z <= zEnd; z += step) {
				for (int y = yStart; y <= maxY; y += step) {
					if (WorldDensity.isOpen(fd, x, y, z)) {
						cells.add(new int[] {x, y, z});
						open.add(key(x, y, z));
					}
				}
			}
		}

		// 2) Keep only faces where open space meets solid rock
		List<double[]> next = new ArrayList<>();
		int s = step;
		for (int[] c : cells) {
			int x = c[0], y = c[1], z = c[2];
			if (!open.contains(key(x - s, y, z))) next.add(new double[] {
					x, y, z,  x, y, z + s,  x, y + s, z + s,  x, y + s, z});
			if (!open.contains(key(x + s, y, z))) next.add(new double[] {
					x + s, y, z,  x + s, y + s, z,  x + s, y + s, z + s,  x + s, y, z + s});
			if (!open.contains(key(x, y - s, z))) next.add(new double[] {
					x, y, z,  x + s, y, z,  x + s, y, z + s,  x, y, z + s});
			if (!open.contains(key(x, y + s, z))) next.add(new double[] {
					x, y + s, z,  x, y + s, z + s,  x + s, y + s, z + s,  x + s, y + s, z});
			if (!open.contains(key(x, y, z - s))) next.add(new double[] {
					x, y, z,  x, y + s, z,  x + s, y + s, z,  x + s, y, z});
			if (!open.contains(key(x, y, z + s))) next.add(new double[] {
					x, y, z + s,  x + s, y, z + s,  x + s, y + s, z + s,  x, y + s, z + s});
		}

		synchronized (this) {
			faces.clear();
			faces.addAll(next);
			cellCount = cells.size();
			lastSeed = SeedCaveConfig.seed;
			lastPx = px;
			lastPy = py;
			lastPz = pz;
		}
	}

	/** Packs grid coordinates into one long key for fast lookup. */
	private static long key(int x, int y, int z) {
		final int OFF = 1 << 20;
		long kx = (x + OFF) & 0x1FFFFFL;
		long ky = (y + OFF) & 0x1FFFFFL;
		long kz = (z + OFF) & 0x1FFFFFL;
		return (kx << 42) | (kz << 21) | ky;
	}
}
