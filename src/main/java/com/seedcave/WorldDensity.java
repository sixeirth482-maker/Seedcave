package com.seedcave;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Reads the real finalDensity of the integrated (singleplayer) server.
 * Signatures verified from the 1.21.11 mapped jar:
 *   MinecraftServer.overworld() -> ServerLevel
 *   ServerLevel.getChunkSource() -> ServerChunkCache
 *   ServerChunkCache.randomState() -> RandomState
 *   RandomState.router() -> NoiseRouter
 *   NoiseRouter.finalDensity() -> DensityFunction
 *   DensityFunction.compute(FunctionContext) -> double
 *   DensityFunction.SinglePointContext(int, int, int)
 */
public final class WorldDensity {
	private WorldDensity() {}

	/** Returns the integrated server, or null when not playing singleplayer. */
	public static MinecraftServer singleplayerServer() {
		return Minecraft.getInstance().getSingleplayerServer();
	}

	/** Must be called on the server thread. */
	public static DensityFunction finalDensity(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level == null) return null;
		RandomState rs = level.getChunkSource().randomState();
		NoiseRouter router = rs.router();
		return router.finalDensity();
	}

	/** Vanilla rule: density <= 0 means empty space (cave, or fluid-filled cave). */
	public static boolean isOpen(DensityFunction fd, int x, int y, int z) {
		return fd.compute(new DensityFunction.SinglePointContext(x, y, z)) <= 0.0;
	}
}
