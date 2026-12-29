package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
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
        // gentle swell
        float time = ship.tickCount + partialTick;
        pose.translate(0, Math.sin(time * 0.07) * 0.035, 0);
        pose.mulPose(Axis.XP.rotationDegrees((float) Math.sin(time * 0.05) * 0.6F));
        pose.mulPose(Axis.ZP.rotationDegrees((float) Math.cos(time * 0.04) * 0.8F));
        pose.mulPose(Axis.YP.rotationDegrees(ship.baseYaw() - yaw));
        var dispatcher = net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
        ship.blocks().forEach((rel, state) -> {
            pose.pushPose();
            pose.translate(rel.getX() - 0.5, rel.getY(), rel.getZ() - 0.5);
            dispatcher.renderSingleBlock(state, pose, buffer, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        });
        pose.popPose();
        super.render(ship, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ShipEntity ship) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
