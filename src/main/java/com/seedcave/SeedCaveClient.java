package com.seedcave;

import java.util.List;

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
import net.minecraft.world.phys.Vec3;

public class SeedCaveClient implements ClientModInitializer {
	private static KeyMapping toggleKey;

	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("seedcave", "main"));

	// Pink-purple tint (alpha comes from SeedCaveConfig.fillAlpha)
	private static final float FILL_R = 0.85f, FILL_G = 0.4f, FILL_B = 0.95f;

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
					if (SeedCaveConfig.enabled && WorldDensity.singleplayerServer() == null) {
						client.player.displayClientMessage(
								Component.literal("[SeedCave] ใช้ได้เฉพาะ singleplayer ตอนนี้"), true);
					}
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

		MultiBufferSource consumers = context.consumers();
		if (consumers == null) return;

		// Camera-relative transform built manually (context.camera()/matrixStack() don't exist in 1.21.11)
		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		PoseStack matrices = new PoseStack();
		matrices.translate(-cam.x, -cam.y, -cam.z);

		VertexConsumer fill = consumers.getBuffer(RenderTypes.debugFilledBox());
		PoseStack.Pose pose = matrices.last();

		boolean xray = SeedCaveConfig.xray;
		if (xray) {
			GL11.glDisable(GL11.GL_DEPTH_TEST); // see wall coatings through terrain
			GL11.glEnable(GL11.GL_BLEND);
		}
		try {
			synchronized (CaveScanCache.INSTANCE) {
				List<double[]> faces = CaveScanCache.INSTANCE.faces();
				for (double[] q : faces) {
					drawQuad(pose, fill, q);
				}
			}
			// Flush this buffer type or nothing appears
			if (consumers instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch(RenderTypes.debugFilledBox());
			}
		} finally {
			if (xray) {
				GL11.glEnable(GL11.GL_DEPTH_TEST);
			}
		}
	}

	/** q = 4 corners x (x,y,z) */
	private static void drawQuad(PoseStack.Pose pose, VertexConsumer c, double[] q) {
		float a = SeedCaveConfig.fillAlpha;
		for (int i = 0; i < 12; i += 3) {
			c.addVertex(pose, (float) q[i], (float) q[i + 1], (float) q[i + 2])
					.setColor(FILL_R, FILL_G, FILL_B, a);
		}
	}
}
