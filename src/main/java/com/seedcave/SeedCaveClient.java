package com.seedcave;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SeedCaveClient implements ClientModInitializer {
	private static KeyMapping toggleKey;

	@Override
	public void onInitializeClient() {
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.seedcave.toggle",
				GLFW.GLFW_KEY_K,
				"key.categories.seedcave"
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
					// light first scan — keep radius modest on phones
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

		synchronized (CaveScanCache.INSTANCE) {
			for (AABB box : cells) {
				// Uses vanilla helper so vertex format includes LineWidth on 1.21.x
				LevelRenderer.renderLineBox(
						matrices,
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
