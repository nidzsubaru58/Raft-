package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.model.data.ModelData;

public class ShipRenderer extends EntityRenderer<ShipEntity> {
    public ShipRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ShipEntity ship, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        // ride the waves: sample the water at bow, stern, port and starboard
        float time = ship.tickCount + partialTick;
        float roll = Mth.lerp(partialTick, ship.rollO, ship.roll);
        float pitch = Mth.lerp(partialTick, ship.pitchO, ship.pitch);
        double now = ship.level().getGameTime() + partialTick;
        float storm = ship.level().getThunderLevel(partialTick);
        double radius = ship.radius();
        var forward = net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw).scale(radius);
        double x = Mth.lerp(partialTick, ship.xo, ship.getX()), z = Mth.lerp(partialTick, ship.zo, ship.getZ());
        double bow = Waves.height(x + forward.x, z + forward.z, now, storm);
        double stern = Waves.height(x - forward.x, z - forward.z, now, storm);
        double left = Waves.height(x + forward.z, z - forward.x, now, storm);
        double right = Waves.height(x - forward.z, z + forward.x, now, storm);
        double damp = 1.0 / (1.0 + ship.blocks().size() / 600.0);
        pose.translate(0, (bow + stern + left + right) / 4 * damp, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees((float) (-Math.toDegrees(Math.atan2(bow - stern, 2 * radius)) * damp) - pitch));
        pose.mulPose(Axis.ZP.rotationDegrees((float) (Math.toDegrees(Math.atan2(left - right, 2 * radius)) * damp) + roll));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.YP.rotationDegrees(ship.baseYaw() - yaw));
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        ship.hull().forEach(rel -> {
            BlockState state = ship.blocks().get(rel);
            pose.pushPose();
            pose.translate(rel.getX() - 0.5, rel.getY(), rel.getZ() - 0.5);
            if (state.is(RaftSurvival.WHEEL.get())) {
                helm(ship, state, partialTick, pose, buffer, light);
            } else if (state.getBlock() instanceof PropellerBlock && ship.spins(rel)) {
                propeller(ship, state, partialTick, pose, buffer, light);
            } else if (state.getBlock() instanceof AnchorBlock) {
                boolean down = ship.isAnchored() && state.getValue(AnchorBlock.TIED);
                if (down) AnchorRenderer.lowered(state, pose, buffer, light);
                else dispatcher.renderSingleBlock(state.setValue(AnchorBlock.DROPPED, false), pose, buffer, light,
                        OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                AnchorRenderer.rope(state, down, pose, buffer, light);
            } else {
                dispatcher.renderSingleBlock(state, pose, buffer, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            }
            pose.popPose();
        });
        pose.popPose();
        super.render(ship, yaw, partialTick, pose, buffer, light);
    }

    public static final ModelResourceLocation BASE = part("block/helm_base");
    public static final ModelResourceLocation SPIN = part("block/helm_spin");

    private static ModelResourceLocation part(String path) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, path));
    }

    private void helm(ShipEntity ship, BlockState state, float partialTick, PoseStack pose,
                      MultiBufferSource buffer, int light) {
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(SteeringWheelBlock.FACING).toYRot()));
        pose.translate(-0.5, 0, -0.5);
        draw(BASE, state, pose, buffer, light);
        pose.translate(0.5, 0.625, 0.5);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, ship.wheelO, ship.wheel)));
        pose.translate(-0.5, -0.625, -0.5);
        draw(SPIN, state, pose, buffer, light);
    }

    public static final List<ModelResourceLocation> HUBS = RaftSurvival.PROPELLERS.stream()
            .map(p -> part("block/" + p.getId().getPath() + "_hub")).toList();
    public static final List<ModelResourceLocation> BLADES = RaftSurvival.PROPELLERS.stream()
            .map(p -> part("block/" + p.getId().getPath() + "_blades")).toList();

    private void propeller(ShipEntity ship, BlockState state, float partialTick, PoseStack pose,
                           MultiBufferSource buffer, int light) {
        int size = 0;
        while (!state.is(RaftSurvival.PROPELLERS.get(size).get())) size++;
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(PropellerBlock.FACING).toYRot()));
        pose.translate(-0.5, -0.5, -0.5);
        draw(HUBS.get(size), state, pose, buffer, light);
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, ship.bladesO, ship.blades)));
        pose.translate(-0.5, -0.5, -0.5);
        draw(BLADES.get(size), state, pose, buffer, light);
    }

    private void draw(ModelResourceLocation id, BlockState state, PoseStack pose, MultiBufferSource buffer, int light) {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.cutoutBlockSheet()), state, minecraft.getModelManager().getModel(id),
                1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    @Override
    public ResourceLocation getTextureLocation(ShipEntity ship) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
