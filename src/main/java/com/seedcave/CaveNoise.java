package com.seedcave;

/**
 * Approximate underground cavity density from world seed.
 * Not a 1:1 replica of vanilla 1.21 carvers — tuned for readable overlay.
 */
public final class CaveNoise {
	private CaveNoise() {}

	/** Returns roughly -1..1; higher = more cave-like. */
	public static double density(long seed, int x, int y, int z) {
		// stretch vertical so caves look elongated like tunnels
		double nx = x * 0.018;
		double ny = y * 0.028;
		double nz = z * 0.018;

		double n1 = OpenSimplex2S.noise3(seed, nx, ny, nz);
		double n2 = OpenSimplex2S.noise3(seed + 17, nx * 2.1, ny * 2.1, nz * 2.1) * 0.5;
		double n3 = OpenSimplex2S.noise3(seed + 31, nx * 4.3, ny * 3.0, nz * 4.3) * 0.25;

		double combined = n1 + n2 + n3;

		// Prefer mid-deep band (not surface, not void)
		double depthBoost = 0;
		if (y < 40 && y > -48) {
			depthBoost = 0.12;
		}
		if (y < 0 && y > -56) {
			depthBoost += 0.08;
		}
		return combined + depthBoost;
	}

	public static boolean isCave(long seed, int x, int y, int z, double threshold) {
		return density(seed, x, y, z) > threshold;
	}
}
