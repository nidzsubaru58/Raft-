package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the rope, and the anchor hanging low once it is dropped. */
public class AnchorRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    private static final double SINK = 1.5;

    @Override
    public void render(AnchorBlockEntity anchor, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        BlockState state = anchor.getBlockState();
        boolean dropped = state.getValue(AnchorBlock.DROPPED);
        if (dropped) lowered(state, pose, buffer, light);
        rope(state, dropped, pose, buffer, light);
    }

    static void lowered(BlockState state, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.translate(0, -SINK, 0);
        block(state.setValue(AnchorBlock.DROPPED, false), pose, buffer, light);
        pose.popPose();
    }

    static void rope(BlockState state, boolean dropped, PoseStack pose, MultiBufferSource buffer, int light) {
        if (!state.getValue(AnchorBlock.TIED)) return;
        Vec3 from = new Vec3(0.5, 1.75 - (dropped ? SINK : 0), 0.5);
        Vec3 to = Vec3.atLowerCornerOf(AnchorBlock.fence(state)).add(0.5, 0.9, 0.5);
        Vec3 line = to.subtract(from);
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(line.x, line.z)));
        pose.mulPose(Axis.XP.rotation((float) -Math.atan2(line.y, Math.hypot(line.x, line.z))));
        pose.scale(0.1F, 0.1F, (float) line.length());
        pose.translate(-0.5, -0.5, 0);
        block(Blocks.BROWN_WOOL.defaultBlockState(), pose, buffer, light);
        pose.popPose();
    }

    private static void block(BlockState state, PoseStack pose, MultiBufferSource buffer, int light) {
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffer, light,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    @Override
    public AABB getRenderBoundingBox(AnchorBlockEntity anchor) {
        return new AABB(anchor.getBlockPos()).inflate(5);
    }
}
