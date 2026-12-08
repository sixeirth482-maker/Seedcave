package com.seedcave;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderTypes;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SeedCaveClient implements ClientModInitializer {
	private static KeyMapping toggleKey;

	/** 1.21.x KeyMapping requires a Category object, not a raw String. */
	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("seedcave", "main"));

	@Override
	public void onInitializeClient() {
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.seedcave.toggle",
				GLFW.GLFW_KEY_K,
				CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.consumeClick()) {
				SeedCaveConfig.enabled = !SeedCaveConfig.enabled;
				if (client.player != null) {
					client.player.displayClientMessage(
							Component.literal("[SeedCave] " + (SeedCaveConfig.enabled ? "ON seed=" + SeedCaveConfig.seed : "OFF")),
							true
					);
				}
				if (SeedCaveConfig.enabled && client.player != null) {
					CaveScanCache.INSTANCE.rescan(
							client.player.blockPosition().getX(),
							client.player.blockPosition().getY(),
							client.player.blockPosition().getZ()
					);
				}
			}
			if (client.player != null && SeedCaveConfig.enabled) {
				CaveScanCache.INSTANCE.tick(client.player.blockPosition());
			}
		});

		// 1.21.11 Fabric API: AFTER_TRANSLUCENT was replaced. END_MAIN is the closest equivalent.
		WorldRenderEvents.END_MAIN.register(SeedCaveClient::render);
	}

	private static void render(WorldRenderContext context) {
		if (!SeedCaveConfig.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;

		var cells = CaveScanCache.INSTANCE.cells();
		if (cells.isEmpty()) return;

		// Camera comes from the game renderer directly (context.camera() no longer exists).
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();

		// Build our own stack; the world-space offset is applied manually below.
		PoseStack matrices = new PoseStack();

		MultiBufferSource consumers = context.consumers();
		if (consumers == null) return;

		matrices.pushPose();
		matrices.translate(-cam.x, -cam.y, -cam.z);

		VertexConsumer lines = consumers.getBuffer(RenderTypes.lines());
		float r = 0.2f, g = 0.85f, b = 0.75f, a = SeedCaveConfig.lineAlpha;
		PoseStack.Pose pose = matrices.last();

		synchronized (CaveScanCache.INSTANCE) {
			for (AABB box : cells) {
				// 1.21.x: box drawing moved from LevelRenderer to ShapeRenderer; first arg is PoseStack.Pose.
				ShapeRenderer.renderLineBox(
						pose,
						lines,
						box.minX, box.minY, box.minZ,
						box.maxX, box.maxY, box.maxZ,
						r, g, b, a
				);
			}
		}

		matrices.popPose();
	}
}
