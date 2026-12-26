package dev.warfare.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.warfare.Warfare;
import dev.warfare.item.Attachment;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.item.Slot;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the first person gun piece by piece, each where GunAnim puts it. */
public final class GunRenderer {
	private static final class Part {
		final ItemStack stack = new ItemStack(Items.STICK);
		final ItemStackRenderState state = new ItemStackRenderState();

		Part(String name) {
			this.stack.set(DataComponents.ITEM_MODEL, Warfare.id("part/" + name));
		}
	}

	private static final Map<String, Part> PARTS = new HashMap<>();

	/** Where the game puts a held item, before the model's own display transform. */
	private static final float X = 0.56f;
	private static final float Y = -0.52f;
	private static final float Z = -0.72f;

	public static void render(GunSpec gun, ItemStack stack, float partial, float equip, PoseStack pose,
			SubmitNodeCollector collector, int light) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null) return;
		GunModelData.Gun model = GunModelData.of(gun);
		GunAnim.Frame frame = GunAnim.frame(gun, stack, partial);
		float aim = GunController.aim(partial);
		boolean leftArm = player.getMainArm() == HumanoidArm.LEFT;
		float side = leftArm ? -1 : 1;
		ItemDisplayContext context = leftArm ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
				: ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;

		float reload = frame.reload;
		float kick = frame.kick;
		float run = frame.sprint * (1 - reload);
		float still = 1 - aim * 0.85f;
		float inspect = frame.inspect;
		Loadout loadout = Loadout.of(stack);
		Attachment sight = loadout.get(Slot.SIGHT);
		// Another sight sits higher or lower than the gun's own, and the eye follows it.
		float aimY = model.aim()[1];
		if (sight != null) aimY -= (model.mount() + GunModelData.eye(sight) - model.sight()) * model.scale() / 16f;

		// Where the camera is, before the gun is turned: the elbows stay put while the hands move.
		Matrix4f camera = new Matrix4f(pose.last().pose());
		// Bulky guns already fill the view, so they are not lifted as far.
		float lifted = gun == GunSpec.P90 || gun == GunSpec.M249 || gun == GunSpec.AA12 ? 0.4f : 1f;

		pose.pushPose();
		pose.translate(side * model.aim()[0] * aim, aimY * aim, model.aim()[2] * aim);
		// Breathing.
		pose.translate(0.0022f * Math.sin(frame.time * 0.045f) * still, 0.004f * Math.sin(frame.time * 0.09f) * still, 0);
		// While reloading the gun comes up towards the middle so the magazine can be seen.
		pose.translate(side * -0.2f * reload * lifted, 0.2f * reload * lifted, -0.06f * reload);
		pose.translate(side * -0.14f * run, -0.07f * run, 0);
		// Working on the gun: brought to the middle with the muzzle turned to the left.
		pose.translate(side * -0.2f * inspect, 0.09f * inspect, -0.04f * inspect);
		pose.translate(0f, 0.015f * kick * (1f - aim * 0.7f) + frame.lift, 0.09f * kick);
		// Rotations turn around the place where the gun is held.
		pose.translate(side * X, Y, Z);
		pose.rotateDegrees(Axis.XP, kick * (5f - 3.5f * aim) + reload * 8f + frame.pitch * still - 8f * run + 3f * inspect);
		pose.rotateDegrees(Axis.ZP, side * (reload * -22f + frame.roll * still - 9f * inspect));
		pose.rotateDegrees(Axis.YP, side * (reload * 14f + run * 34f + 40f * inspect));
		pose.translate(side * -X, -Y, -Z);

		float base = Y - 0.6f * equip;
		Matrix4f toGun = new Matrix4f(pose.last().pose()).invert().mul(camera);
		for (String name : model.parts()) {
			if (name.equals("sleeve")) {
				// Elbows sit at about the depth of the gun: any closer to the camera and a sleeve fills the screen.
				forearm(gun, model, context, side, pose, collector, light, toGun,
						new Vector3f(side * 0.78f, -0.85f - 0.6f * equip, -0.55f), model.rightWrist(), frame.rhand, base);
				forearm(gun, model, context, side, pose, collector, light, toGun,
						new Vector3f(side * -0.65f, -0.7f - 0.6f * equip, -0.65f), model.leftWrist(), frame.lhand, base);
				continue;
			}
			// An attached sight or stock takes the place of the gun's own.
			if (name.equals("sight") && sight != null || name.equals("stock") && loadout.get(Slot.STOCK) != null) continue;
			float[] offset = null;
			float tilt = 0;
			switch (name) {
				case "mag" -> {
					if (!frame.magVisible) continue;
					offset = frame.mag;
					tilt = frame.magTilt;
				}
				case "bolt" -> offset = frame.bolt;
				case "pump" -> offset = frame.pump;
				case "rhand" -> offset = frame.rhand;
				case "lhand" -> offset = frame.lhand;
				case "shell" -> {
					if (!frame.shellVisible) continue;
					offset = frame.shell;
				}
				default -> {
				}
			}
			piece(gun, model, name, offset, tilt, context, side, base, pose, collector, light);
		}
		for (Slot slot : Slot.values()) {
			Attachment attachment = loadout.get(slot);
			if (attachment == null) continue;
			float[] offset = null;
			float tilt = 0;
			if (slot == Slot.MAGAZINE) {
				if (!frame.magVisible) continue;
				offset = frame.mag;
				tilt = frame.magTilt;
			} else if (slot == Slot.SIGHT && model.pistol() && gun != GunSpec.UZI) {
				// A pistol's sight rides on the slide.
				offset = frame.bolt;
			} else if (slot == Slot.GRIP && gun == GunSpec.M870) {
				offset = frame.pump;
			}
			piece(gun, model, "att_" + attachment.id, offset, tilt, context, side, base, pose, collector, light);
		}
		pose.popPose();
	}

	/** One separately drawn piece, moved from its place in the gun by an offset in model pixels. */
	private static void piece(GunSpec gun, GunModelData.Gun model, String name, float[] offset, float tilt,
			ItemDisplayContext context, float side, float base, PoseStack pose, SubmitNodeCollector collector, int light) {
		Part part = part(gun, name, context);
		pose.pushPose();
		if (offset != null) {
			float unit = model.scale() / 16f;
			pose.translate(side * offset[0] * unit, offset[1] * unit, offset[2] * unit);
			if (tilt != 0) {
				// Turn the magazine about its own place in the gun.
				float px = side * (X + model.hand()[0]) + model.scale() * (model.mag()[0] / 16f - 0.5f);
				float py = base + model.hand()[1] + model.scale() * (model.mag()[1] / 16f - 0.5f);
				float pz = Z + model.hand()[2] + model.scale() * (model.mag()[2] / 16f - 0.5f);
				pose.translate(px, py, pz);
				pose.rotateDegrees(Axis.XP, tilt);
				pose.translate(-px, -py, -pz);
			}
		}
		pose.translate(side * X, base, Z);
		part.state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	private static Part part(GunSpec gun, String name, ItemDisplayContext context) {
		Minecraft client = Minecraft.getInstance();
		Part part = PARTS.computeIfAbsent(gun.id + "_" + name, Part::new);
		client.getItemModelResolver().updateForLiving(part.state, part.stack, context, client.player);
		return part;
	}

	/** A sleeve from the glove to an elbow below the edge of the screen. */
	private static void forearm(GunSpec gun, GunModelData.Gun model, ItemDisplayContext context, float side,
			PoseStack pose, SubmitNodeCollector collector, int light, Matrix4f toGun, Vector3f elbow, float[] wrist,
			float[] offset, float base) {
		float scale = model.scale();
		float handX = side * model.hand()[0];
		float handY = model.hand()[1];
		float handZ = model.hand()[2];
		Vector3f from = new Vector3f(side * X + handX + scale * ((wrist[0] + side * offset[0]) / 16f - 0.5f),
				base + handY + scale * ((wrist[1] + offset[1]) / 16f - 0.5f),
				Z + handZ + scale * ((wrist[2] + offset[2]) / 16f - 0.5f));
		// A hand reaching far forward takes its elbow along, so the arm does not turn into a long pole.
		// It drops as it goes, which keeps the end of the sleeve below the screen.
		float ahead = Math.max(-0.7f, Math.min(0f, scale * offset[2] / 16f) * 0.9f);
		elbow.add(0f, ahead * 0.8f, ahead);
		Vector3f along = toGun.transformPosition(elbow).sub(from);
		float length = along.length();
		// Each hand has its own copy: a model state can only be submitted once per frame.
		Part part = part(gun, "sleeve", context);
		pose.pushPose();
		pose.translate(from.x, from.y, from.z);
		pose.rotate(new Quaternionf().rotationTo(0, 0, 1, along.x, along.y, along.z));
		// The sleeve model is one block long, starting in the middle of the model space.
		pose.scale(1f, 1f, length / scale);
		pose.translate(-handX, -handY, -handZ);
		part.state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}
}
