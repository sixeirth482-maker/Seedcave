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
import net.minecraft.client.renderer.rendertype.RenderTypes;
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
		Vec3 cam = mc.gameRenderer.getMainCamera().position();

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
				drawBox(pose, lines, box, r, g, b, a);
			}
		}

		matrices.popPose();
	}

	/** Draws the 12 edges of an AABB as lines (no dependency on ShapeRenderer). */
	private static void drawBox(PoseStack.Pose pose, VertexConsumer c, AABB box,
			float r, float g, float b, float a) {
		double x0 = box.minX, y0 = box.minY, z0 = box.minZ;
		double x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;
		// 12 edges: 4 along X, 4 along Y, 4 along Z
		double[][] pts = {
			{x0,y0,z0, x1,y0,z0}, {x0,y1,z0, x1,y1,z0}, {x0,y0,z1, x1,y0,z1}, {x0,y1,z1, x1,y1,z1},
			{x0,y0,z0, x0,y1,z0}, {x1,y0,z0, x1,y1,z0}, {x0,y0,z1, x0,y1,z1}, {x1,y0,z1, x1,y1,z1},
			{x0,y0,z0, x0,y0,z1}, {x1,y0,z0, x1,y0,z1}, {x0,y1,z0, x0,y1,z1}, {x1,y1,z0, x1,y1,z1}
		};
		for (double[] e : pts) {
			float dx = (float) (e[3] - e[0]), dy = (float) (e[4] - e[1]), dz = (float) (e[5] - e[2]);
			float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (len == 0f) continue;
			float nx = dx / len, ny = dy / len, nz = dz / len;
			c.addVertex(pose, (float) e[0], (float) e[1], (float) e[2]).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
			c.addVertex(pose, (float) e[3], (float) e[4], (float) e[5]).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
		}
	}
}
