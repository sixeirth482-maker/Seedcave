package com.seedcave;

/** Compact OpenSimplex2S-style 3D noise (public domain algorithm family). */
public final class OpenSimplex2S {
	private static final long PRIME_X = 0x5205402B927EAA3DL;
	private static final long PRIME_Y = 0x598CD327003817B5L;
	private static final long PRIME_Z = 0x5BCC226EFBabb818L;
	private static final long HASH_MULTIPLIER = 0x53A3F91ACFF72213L;

	private OpenSimplex2S() {}

	public static double noise3(long seed, double x, double y, double z) {
		// Rotate to avoid axis-aligned artifacts
		double r = (2.0 / 3.0) * (x + y + z);
		double xr = r - x, yr = r - y, zr = r - z;

		int xsb = fastFloor(xr), ysb = fastFloor(yr), zsb = fastFloor(zr);
		double xi = xr - xsb, yi = yr - ysb, zi = zr - zsb;

		double value = 0;
		value += contrib(seed, xsb, ysb, zsb, xi, yi, zi);
		value += contrib(seed, xsb + 1, ysb, zsb, xi - 1, yi, zi);
		value += contrib(seed, xsb, ysb + 1, zsb, xi, yi - 1, zi);
		value += contrib(seed, xsb, ysb, zsb + 1, xi, yi, zi - 1);
		value += contrib(seed, xsb + 1, ysb + 1, zsb, xi - 1, yi - 1, zi);
		value += contrib(seed, xsb + 1, ysb, zsb + 1, xi - 1, yi, zi - 1);
		value += contrib(seed, xsb, ysb + 1, zsb + 1, xi, yi - 1, zi - 1);
		value += contrib(seed, xsb + 1, ysb + 1, zsb + 1, xi - 1, yi - 1, zi - 1);
		return value;
	}

	private static double contrib(long seed, int xsb, int ysb, int zsb, double dx, double dy, double dz) {
		double attn = 0.75 - dx * dx - dy * dy - dz * dz;
		if (attn <= 0) return 0;
		long hash = seed ^ (xsb * PRIME_X) ^ (ysb * PRIME_Y) ^ (zsb * PRIME_Z);
		hash *= HASH_MULTIPLIER;
		hash ^= hash >>> 32;
		// gradient from hash
		int idx = (int) (hash & 15);
		double gx = GRAD[idx][0], gy = GRAD[idx][1], gz = GRAD[idx][2];
		double extr = dx * gx + dy * gy + dz * gz;
		attn *= attn;
		return attn * attn * extr;
	}

	private static final double[][] GRAD = {
		{1, 1, 0}, {-1, 1, 0}, {1, -1, 0}, {-1, -1, 0},
		{1, 0, 1}, {-1, 0, 1}, {1, 0, -1}, {-1, 0, -1},
		{0, 1, 1}, {0, -1, 1}, {0, 1, -1}, {0, -1, -1},
		{1, 1, 0}, {-1, 1, 0}, {0, -1, 1}, {0, -1, -1}
	};

	private static int fastFloor(double x) {
		int xi = (int) x;
		return x < xi ? xi - 1 : xi;
	}
}
