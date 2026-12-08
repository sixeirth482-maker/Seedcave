package com.seedcave;

/** Runtime settings (edit then rebuild). */
public final class SeedCaveConfig {
	/** Donut-related seed you used before — change if needed. */
	public static long seed = 6608149111735331168L;

	public static boolean enabled = false;

	/** Higher = fewer cells. Try 0.32–0.40 if too dense. */
	public static double threshold = 0.32;

	/** Chunk radius (keep 3–4 on phones). */
	public static int chunkRadius = 3;

	public static int minY = -56;
	public static int maxY = 32;

	/** 2–4 recommended on mobile. */
	public static int step = 3;

	public static float fillAlpha = 0.35f;
	public static float lineAlpha = 0.75f;

	public static int rescanTicks = 15;

	private SeedCaveConfig() {}
}
