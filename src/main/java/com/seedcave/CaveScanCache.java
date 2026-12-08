package com.seedcave;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;

/**
 * Holds the last scan. Stores only the EXPOSED faces of cave cells (the walls),
 * not the cave air itself, so the overlay coats the blocks around a cavity.
 */
public final class CaveScanCache {
	public static final CaveScanCache INSTANCE = new CaveScanCache();

	/** Each entry is one quad: 4 corners x (x,y,z) = 12 doubles. */
	private final List<double[]> faces = new ArrayList<>();
	private int cellCount;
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
		long seed = SeedCaveConfig.seed;
		int step = Math.max(1, SeedCaveConfig.step);
		int radius = Math.max(1, SeedCaveConfig.chunkRadius) * 16;
		double threshold = SeedCaveConfig.threshold;
		int minY = SeedCaveConfig.minY;
		int maxY = SeedCaveConfig.maxY;

		// Snap the grid to multiples of step so cells stay aligned between rescans
		int xStart = Math.floorDiv(px - radius, step) * step;
		int xEnd = px + radius;
		int zStart = Math.floorDiv(pz - radius, step) * step;
		int zEnd = pz + radius;
		int yStart = Math.floorDiv(minY, step) * step;

		// 1) Find every cave cell (grid-aligned origin)
		Set<Long> cave = new HashSet<>();
		List<int[]> cells = new ArrayList<>();
		for (int x = xStart; x <= xEnd; x += step) {
			for (int z = zStart; z <= zEnd; z += step) {
				for (int y = yStart; y <= maxY; y += step) {
					if (CaveNoise.isCave(seed, x, y, z, threshold)) {
						cells.add(new int[] {x, y, z});
						cave.add(key(x, y, z));
					}
				}
			}
		}

		// 2) Keep only the faces where a cave cell touches solid rock
		List<double[]> next = new ArrayList<>();
		for (int[] c : cells) {
			int x = c[0], y = c[1], z = c[2];
			int s = step;
			if (!cave.contains(key(x - s, y, z))) next.add(new double[] {
					x, y, z,  x, y, z + s,  x, y + s, z + s,  x, y + s, z});          // -X wall
			if (!cave.contains(key(x + s, y, z))) next.add(new double[] {
					x + s, y, z,  x + s, y + s, z,  x + s, y + s, z + s,  x + s, y, z + s}); // +X wall
			if (!cave.contains(key(x, y - s, z))) next.add(new double[] {
					x, y, z,  x + s, y, z,  x + s, y, z + s,  x, y, z + s});          // -Y floor
			if (!cave.contains(key(x, y + s, z))) next.add(new double[] {
					x, y + s, z,  x, y + s, z + s,  x + s, y + s, z + s,  x + s, y + s, z}); // +Y ceiling
			if (!cave.contains(key(x, y, z - s))) next.add(new double[] {
					x, y, z,  x, y + s, z,  x + s, y + s, z,  x + s, y, z});          // -Z wall
			if (!cave.contains(key(x, y, z + s))) next.add(new double[] {
					x, y, z + s,  x + s, y, z + s,  x + s, y + s, z + s,  x, y + s, z + s}); // +Z wall
		}

		synchronized (this) {
			faces.clear();
			faces.addAll(next);
			cellCount = cells.size();
			lastSeed = seed;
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
