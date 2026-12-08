package com.seedcave;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Holds last scan results for rendering. */
public final class CaveScanCache {
	public static final CaveScanCache INSTANCE = new CaveScanCache();

	private final List<AABB> cells = new ArrayList<>();
	private long lastSeed;
	private int lastPx, lastPz, lastPy;
	private int tickCounter;

	private CaveScanCache() {}

	public synchronized List<AABB> cells() {
		return cells;
	}

	public void tick(BlockPos playerPos) {
		if (!SeedCaveConfig.enabled) {
			synchronized (this) {
				cells.clear();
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
		// Skip rescan if player barely moved and seed unchanged
		if (SeedCaveConfig.seed == lastSeed
				&& Math.abs(px - lastPx) < 8
				&& Math.abs(pz - lastPz) < 8
				&& Math.abs(py - lastPy) < 8
				&& !cells.isEmpty()) {
			return;
		}
		rescan(px, py, pz);
	}

	public void rescan(int px, int py, int pz) {
		long seed = SeedCaveConfig.seed;
		int step = Math.max(1, SeedCaveConfig.step);
		int radius = Math.max(1, SeedCaveConfig.chunkRadius) * 16;
		double threshold = SeedCaveConfig.threshold;

		List<AABB> next = new ArrayList<>();
		int minY = SeedCaveConfig.minY;
		int maxY = SeedCaveConfig.maxY;

		for (int x = px - radius; x <= px + radius; x += step) {
			for (int z = pz - radius; z <= pz + radius; z += step) {
				for (int y = minY; y <= maxY; y += step) {
					if (CaveNoise.isCave(seed, x, y, z, threshold)) {
						next.add(new AABB(x, y, z, x + step, y + step, z + step));
					}
				}
			}
		}

		synchronized (this) {
			cells.clear();
			cells.addAll(next);
			lastSeed = seed;
			lastPx = px;
			lastPy = py;
			lastPz = pz;
		}
	}

	public synchronized int size() {
		return cells.size();
	}
}
