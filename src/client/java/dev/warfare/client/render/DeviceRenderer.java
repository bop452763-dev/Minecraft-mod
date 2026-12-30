package dev.warfare.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.warfare.Warfare;
import dev.warfare.client.Detector;
import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.DeviceKind;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Draws a mine or a charge with the model of its item, lying on the surface it was put on. */
public class DeviceRenderer extends EntityRenderer<DeviceEntity, DeviceRenderer.State> {
	/** One stack for every model that can be shown. */
	private static final Map<String, ItemStack> STACKS = new HashMap<>();

	public static class State extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public Direction face = Direction.UP;
		public Vec3 anchor = Vec3.ZERO;
	}

	public DeviceRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(DeviceEntity entity, State state, float partial) {
		super.extractRenderState(entity, state, partial);
		state.face = entity.face();
		state.anchor = entity.anchor();
		String model = entity.kind().id;
		int timer = entity.timer();
		// The lamp of a running charge blinks, faster towards the end.
		if (entity.kind() == DeviceKind.C4 && timer >= 0 && timer / (timer > 60 ? 8 : 3) % 2 == 0) model = "c4_lit";
		ItemStack stack = STACKS.computeIfAbsent(model, name -> {
			ItemStack made = new ItemStack(Items.STICK);
			made.set(DataComponents.ITEM_MODEL, Warfare.id(name));
			return made;
		});
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForLiving(state.item, stack, ItemDisplayContext.NONE, client.player);
		// A detector in the hand shows where devices are, through walls too.
		if (Detector.reveals(entity)) state.outlineColor = 0xFFFF5030;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(state.anchor.x, state.anchor.y, state.anchor.z);
		// The model stands on a floor; turn it so that its floor is the wall or ceiling, its front end up.
		switch (state.face) {
			case DOWN -> pose.rotateDegrees(Axis.XP, 180);
			case NORTH -> {
				pose.rotateDegrees(Axis.XP, -90);
				pose.rotateDegrees(Axis.YP, 180);
			}
			case SOUTH -> pose.rotateDegrees(Axis.XP, 90);
			case EAST -> {
				pose.rotateDegrees(Axis.ZP, -90);
				pose.rotateDegrees(Axis.YP, 90);
			}
			case WEST -> {
				pose.rotateDegrees(Axis.ZP, 90);
				pose.rotateDegrees(Axis.YP, -90);
			}
			default -> {
			}
		}
		// Item models are drawn about their middle.
		pose.translate(0f, 0.5f, 0f);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
