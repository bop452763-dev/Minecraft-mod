package dev.warfare.client.render;

import dev.warfare.Warfare;
import dev.warfare.entity.SoldierEntity;
import dev.warfare.item.GunItem;
import dev.warfare.registry.ModEntities;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

public class SoldierRenderer extends HumanoidMobRenderer<SoldierEntity, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
	public SoldierRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		this.addLayer(new HumanoidArmorLayer<>(this,
				ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
				context.getEquipmentRenderer()));
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new HumanoidRenderState();
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return Warfare.id("textures/entity/" + ModEntities.role(state.entityType).id + ".png");
	}

	/** Both hands on the weapon. */
	@Override
	protected HumanoidModel.ArmPose getArmPose(SoldierEntity soldier, HumanoidArm arm) {
		if (arm == soldier.getMainArm() && soldier.getMainHandItem().getItem() instanceof GunItem && soldier.isAggressive()) {
			return HumanoidModel.ArmPose.CROSSBOW_HOLD;
		}
		return super.getArmPose(soldier, arm);
	}
}
