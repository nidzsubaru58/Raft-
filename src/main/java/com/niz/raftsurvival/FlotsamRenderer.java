package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

public class FlotsamRenderer extends EntityRenderer<Flotsam> {
    public FlotsamRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(Flotsam thing, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        float time = thing.tickCount + partialTick + thing.getId() * 7;
        pose.translate(0, 0.25 + Mth.sin(time * 0.08F) * 0.06, 0);
        pose.mulPose(Axis.YP.rotationDegrees(thing.getId() * 47 % 360));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.06F) * 6));
        boolean crate = thing.isCrate();
        if (!crate) pose.mulPose(Axis.XP.rotationDegrees(90)); // rubbish lies flat on the water
        float scale = crate ? 0.8F : 0.7F;
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(thing.item(),
                crate ? ItemDisplayContext.NONE : ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffer, thing.level(), thing.getId());
        pose.popPose();
        super.render(thing, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Flotsam thing) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
