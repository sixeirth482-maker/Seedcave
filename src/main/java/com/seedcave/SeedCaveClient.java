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

	// สีม่วงของกล่องถ้ำ (RGB) และความทึบ (0 = โปร่ง, 1 = ทึบ)
	private static final float FILL_R = 0.6f, FILL_G = 0.2f, FILL_B = 0.9f;
	private static final float FILL_ALPHA = 0.3f;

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

		Vec3 cam = mc.gameRenderer.getMainCamera().position();

		PoseStack matrices = new PoseStack();

		MultiBufferSource consumers = context.consumers();
		if (consumers == null) return;

		matrices.pushPose();
		matrices.translate(-cam.x, -cam.y, -cam.z);

		// Debug-filled render type: translucent colored quads, POSITION_COLOR vertex format
		VertexConsumer fill = consumers.getBuffer(RenderTypes.debugFilledBox());
		PoseStack.Pose pose = matrices.last();

		synchronized (CaveScanCache.INSTANCE) {
			for (AABB box : cells) {
				drawFilledBox(pose, fill, box);
			}
		}

		matrices.popPose();
	}

	/** วาดกล่องทึบโปร่งแสงสีม่วง 6 หน้า (quad) */
	private static void drawFilledBox(PoseStack.Pose pose, VertexConsumer c, AABB box) {
		float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
		float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

		quad(pose, c, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1); // bottom
		quad(pose, c, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0); // top
		quad(pose, c, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0); // north
		quad(pose, c, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1); // south
		quad(pose, c, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0); // west
		quad(pose, c, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1); // east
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
