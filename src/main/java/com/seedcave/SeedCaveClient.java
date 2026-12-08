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
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SeedCaveClient implements ClientModInitializer {
	private static KeyMapping toggleKey;

	/** 1.21.x KeyMapping requires a Category object, not a raw String. */
	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("seedcave", "main"));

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

		// Fabric API 1.21.11: package moved to ...rendering.v1.world
		WorldRenderEvents.AFTER_TRANSLUCENT.register(SeedCaveClient::render);
	}

	private static void render(WorldRenderContext context) {
		if (!SeedCaveConfig.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;

		var cells = CaveScanCache.INSTANCE.cells();
		if (cells.isEmpty()) return;

		Vec3 cam = context.camera().getPosition();
		PoseStack matrices = context.matrixStack();
		if (matrices == null) return;

		MultiBufferSource consumers = context.consumers();
		if (consumers == null) return;

		matrices.pushPose();
		matrices.translate(-cam.x, -cam.y, -cam.z);

		VertexConsumer lines = consumers.getBuffer(RenderType.lines());
		float r = 0.2f, g = 0.85f, b = 0.75f, a = SeedCaveConfig.lineAlpha;
		PoseStack.Pose pose = matrices.last();

		synchronized (CaveScanCache.INSTANCE) {
			for (AABB box : cells) {
				// 1.21.x: first arg is PoseStack.Pose (not PoseStack)
				LevelRenderer.renderLineBox(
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
