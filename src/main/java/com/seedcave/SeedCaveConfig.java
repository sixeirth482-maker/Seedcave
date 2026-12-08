package com.seedcave;

public final class SeedCaveConfig {
	public static long seed = 6608149111735331168L;

	public static boolean enabled = false;

	/**
	 * Noise threshold. Lower = more cells.
	 * 0.32 was often too strict → 0 cells on screen.
	 */
	public static double threshold = 0.28;

	public static int chunkRadius = 3;

	/** Raised so near-surface cavities can appear. */
	public static int minY = -56;
	public static int maxY = 80;

	public static int step = 3;

	public static float fillAlpha = 0.22f;
	public static float lineAlpha = 0.75f;

	public static int rescanTicks = 15;

	private SeedCaveConfig() {}
}
