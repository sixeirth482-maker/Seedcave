package com.seedcave;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Reads the real finalDensity.
 *  - Singleplayer: from the integrated server's own RandomState (exact world).
 *  - Realms / multiplayer: builds a private RandomState from the seed using the
 *    overworld worldgen data loaded on the client (no server thread access).
 * Signatures verified from the 1.21.11 mapped jar.
 */
public final class WorldDensity {
	private WorldDensity() {}

	/** Returns the integrated server, or null when not playing singleplayer. */
	public static MinecraftServer singleplayerServer() {
		return Minecraft.getInstance().getSingleplayerServer();
	}

	/** Singleplayer. Must be called on the server thread. */
	public static DensityFunction finalDensity(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level == null) return null;
		RandomState rs = level.getChunkSource().randomState();
		NoiseRouter router = rs.router();
		return router.finalDensity();
	}

	/**
	 * Realms / multiplayer. Loads overworld worldgen registries from the client's
	 * ResourceManager, then builds a private RandomState for the given seed.
	 * Slow (parses worldgen JSON): call off the render/tick thread.
	 */
	public static DensityFunction finalDensityFromSeed(ResourceManager rm, long seed) {
		RegistryAccess.Frozen frozen = RegistryDataLoader.load(
				rm, List.of(), RegistryDataLoader.WORLDGEN_REGISTRIES);
		RandomState rs = RandomState.create(frozen, NoiseGeneratorSettings.OVERWORLD, seed);
		return rs.router().finalDensity();
	}

	/** Vanilla rule: density <= 0 means empty space (cave, or fluid-filled cave). */
	public static boolean isOpen(DensityFunction fd, int x, int y, int z) {
		return fd.compute(new DensityFunction.SinglePointContext(x, y, z)) <= 0.0;
	}
}
