package com.seedcave;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Holds the last scan. Stores only the EXPOSED faces of open cells (the walls),
 * not the open space itself, so the overlay coats the blocks around a cavity.
 * The scan runs on the integrated server thread so it never touches world
 * generation state from another thread.
 */
public final class CaveScanCache {
	public static final CaveScanCache INSTANCE = new CaveScanCache();

	/** Each entry is one quad: 4 corners x (x,y,z) = 12 doubles. */
	private final List<double[]> faces = new ArrayList<>();
	private int cellCount;
	private volatile boolean busy;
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
		if (server == null) {
			// Not singleplayer: nothing to read from. Clear and stop.
			synchronized (this) {
				faces.clear();
				cellCount = 0;
			}
			return;
		}
		if (busy) return;
		busy = true;
		// Run on the server thread so density functions are only touched by their owner.
		server.execute(() -> {
			try {
				scanOnServerThread(server, px, py, pz);
			} finally {
				busy = false;
			}
		});
	}

	private void scanOnServerThread(MinecraftServer server, int px, int py, int pz) {
		DensityFunction fd = WorldDensity.finalDensity(server);
		if (fd == null) return;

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
