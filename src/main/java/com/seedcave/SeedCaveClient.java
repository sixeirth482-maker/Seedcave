package com.seedcave;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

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

	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("seedcave", "main"));

	// Purple fill (see-through)
	private static final float FILL_R = 0.65f, FILL_G = 0.25f, FILL_B = 0.95f;
	private static final float FILL_ALPHA = 0.45f;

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
					if (SeedCaveConfig.enabled) {
						CaveScanCache.INSTANCE.rescan(
								client.player.blockPosition().getX(),
								client.player.blockPosition().getY(),
								client.player.blockPosition().getZ()
						);
					}
					int n = CaveScanCache.INSTANCE.size();
					client.player.displayClientMessage(
							Component.literal("[SeedCave] " + (SeedCaveConfig.enabled
									? "ON seed=" + SeedCaveConfig.seed + " cells=" + n
									: "OFF")),
							true
					);
				}
			}
			if (client.player != null && SeedCaveConfig.enabled) {
				CaveScanCache.INSTANCE.tick(client.player.blockPosition());
			}
		});

		WorldRenderEvents.END_MAIN.register(SeedCaveClient::render);
	}

	private static void render(WorldRenderContext context) {
		if (!SeedCaveConfig.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;

		var cells = CaveScanCache.INSTANCE.cells();
		if (cells.isEmpty()) return;

		MultiBufferSource consumers = context.consumers();
		if (consumers == null) return;

		// Camera-relative transform built manually (context.camera()/matrixStack() don't exist in 1.21.11)
		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		PoseStack matrices = new PoseStack();
		matrices.translate(-cam.x, -cam.y, -cam.z);

		VertexConsumer fill = consumers.getBuffer(RenderTypes.debugFilledBox());
		PoseStack.Pose pose = matrices.last();

		// Turn off depth test so cells show through terrain, then restore it.
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		try {
			synchronized (CaveScanCache.INSTANCE) {
				for (AABB box : cells) {
					drawFilledBox(pose, fill, box);
				}
			}

			// Flush this buffer type or nothing appears
			if (consumers instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch(RenderTypes.debugFilledBox());
			}
		} finally {
			GL11.glEnable(GL11.GL_DEPTH_TEST);
		}
	}

	private static void drawFilledBox(PoseStack.Pose pose, VertexConsumer c, AABB box) {
		float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
		float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

		quad(pose, c, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		quad(pose, c, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		quad(pose, c, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
		quad(pose, c, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		quad(pose, c, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
		quad(pose, c, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer c,
			float ax, float ay, float az, float bx, float by, float bz,
			float cx, float cy, float cz, float dx, float dy, float dz) {
		c.addVertex(pose, ax, ay, az).setColor(FILL_R, FILL_G, FILL_B, FILL_ALPHA);
		c.addVertex(pose, bx, by, bz).setColor(FILL_R, FILL_G, FILL_B, FILL_ALPHA);
		c.addVertex(pose, cx, cy, cz).setColor(FILL_R, FILL_G, FILL_B, FILL_ALPHA);
		c.addVertex(pose, dx, dy, dz).setColor(FILL_R, FILL_G, FILL_B, FILL_ALPHA);
	}
}
