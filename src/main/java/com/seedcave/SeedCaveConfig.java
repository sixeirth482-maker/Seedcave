package com.seedcave;

public final class SeedCaveConfig {
	public static long seed = 6608149111735331168L;

	public static boolean enabled = false;

	/**
	 * Noise threshold. Lower = more cells.
	 * 0.32 was often too strict → 0 cells on screen.
	 */
	public static double threshold = 0.28;

	public static int chunkRadius = 2;

	/** Raised so near-surface cavities can appear. */
	public static int minY = -64;
	public static int maxY = 0;   // show only y <= 0 (diamond level and below)

	public static int step = 3;

	public static float fillAlpha = 0.22f;

	/** true = draw through terrain (see caves from the surface). false = normal depth test. */
	public static boolean xray = true;
	public static float lineAlpha = 0.75f;

	public static int rescanTicks = 15;

	private SeedCaveConfig() {}
}
