package dev.warfare.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.warfare.Warfare;
import dev.warfare.client.Detector;
import dev.warfare.entity.TripwireEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

/** A thin wire and the small grenade it is tied to. */
public class TripwireRenderer extends EntityRenderer<TripwireEntity, TripwireRenderer.State> {
	private static final Identifier TEXTURE = Warfare.id("textures/entity/tripwire.png");

	public static class State extends EntityRenderState {
		public final Vector3f end = new Vector3f();
		/** Found by a detector: drawn bright red. */
		public boolean found;
	}

	public TripwireRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TripwireEntity entity, State state, float partial) {
		super.extractRenderState(entity, state, partial);
		state.end.set(entity.end());
		state.found = Detector.reveals(entity);
	}

	@Override
	public boolean shouldRender(TripwireEntity entity, Frustum frustum, double x, double y, double z, float partial) {
		return entity.distanceToSqr(x, y, z) < 64 * 64;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		int light = state.found ? 0xF000F0 : state.lightCoords;
		int tint = state.found ? 0xFFFF3020 : 0xFFFFFFFF;
		Vector3f end = new Vector3f(state.end);
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (matrix, buffer) -> {
			// Upper half of the texture is the wire, lower half the grenade.
			segment(matrix, buffer, new Vector3f(), end, state.found ? 0.016f : 0.008f, 0f, 0.45f, light, tint);
			segment(matrix, buffer, new Vector3f(0, -0.08f, 0), new Vector3f(0, 0.08f, 0), 0.06f, 0.55f, 1f, light, tint);
		});
		super.submit(state, pose, collector, camera);
	}

	/** A square rod from a to b, drawn from both sides. */
	private static void segment(PoseStack.Pose matrix, VertexConsumer buffer, Vector3f a, Vector3f b, float radius,
			float v0, float v1, int light, int tint) {
		Vector3f direction = new Vector3f(b).sub(a).normalize();
		Vector3f side = Math.abs(direction.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		Vector3f u = new Vector3f(direction).cross(side).normalize().mul(radius);
		Vector3f w = new Vector3f(direction).cross(u).normalize().mul(radius);
		Vector3f[] ring = {new Vector3f(u).add(w), new Vector3f(w).sub(u), new Vector3f(u).negate().sub(w), new Vector3f(u).sub(w)};
		for (int i = 0; i < 4; i++) {
			Vector3f p = ring[i];
			Vector3f q = ring[(i + 1) % 4];
			Vector3f[] quad = {new Vector3f(a).add(p), new Vector3f(b).add(p), new Vector3f(b).add(q), new Vector3f(a).add(q)};
			for (int k = 0; k < 4; k++) vertex(matrix, buffer, quad[k], k, v0, v1, light, tint);
			for (int k = 3; k >= 0; k--) vertex(matrix, buffer, quad[k], k, v0, v1, light, tint);
		}
	}

	private static void vertex(PoseStack.Pose matrix, VertexConsumer buffer, Vector3f p, int corner, float v0, float v1,
			int light, int tint) {
		buffer.addVertex(matrix, p.x, p.y, p.z).setColor(tint >> 16 & 255, tint >> 8 & 255, tint & 255, 255)
				.setUv(corner == 1 || corner == 2 ? 1f : 0f, corner >= 2 ? v1 : v0)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
	}
}
