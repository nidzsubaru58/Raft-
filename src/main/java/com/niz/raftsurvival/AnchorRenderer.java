package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the anchor and its chain: from the winch, over the side, down to the water. */
public class AnchorRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    private static final double RING = 1.75;

    @Override
    public void render(AnchorBlockEntity anchor, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        BlockState state = anchor.getBlockState();
        float target = state.getValue(AnchorBlock.DROPPED) ? 1 : 0;
        float now = anchor.getLevel().getGameTime() + partialTick;
        // about two seconds from top to bottom
        if (anchor.progress < 0) anchor.progress = target;
        else anchor.progress = Mth.approach(anchor.progress, target, Math.max(0, now - anchor.drawn) * 0.025F);
        anchor.drawn = now;
        draw(state, anchor.getBlockPos().getY(), anchor.progress, pose, buffer, light);
    }

    /** How far the anchor has to go to get under the sea. */
    private static double depth(double y) {
        return Mth.clamp(y - (Ships.WATER_LINE - 1.6), 1.5, 8);
    }

    static void draw(BlockState state, double y, float progress, PoseStack pose, MultiBufferSource buffer, int light) {
        double sunk = depth(y) * progress;
        pose.pushPose();
        pose.translate(0, -sunk, 0);
        var minecraft = Minecraft.getInstance();
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.cutoutBlockSheet()), state, minecraft.getBlockRenderer().getBlockModel(state),
                1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
        if (!state.getValue(AnchorBlock.TIED)) return;
        Vec3 over = new Vec3(0.5, RING, 0.5);   // where the chain goes over the side
        Vec3 drum = Vec3.atLowerCornerOf(AnchorBlock.winch(state)).add(0.5, 0.85, 0.5);
        double sag = Math.min(0.7, drum.distanceTo(over) * 0.15) * (1 - progress * 0.6);
        Vec3 last = drum;
        for (int i = 1; i <= 8; i++) {
            double t = i / 8.0;
            Vec3 next = drum.lerp(over, t).add(0, -sag * 4 * t * (1 - t), 0);
            chain(last, next, pose, buffer, light);
            last = next;
        }
        if (sunk > 0.05) chain(over, over.add(0, -sunk, 0), pose, buffer, light);
    }

    /** Lays vanilla chain from one point to another, one block length at a time. */
    private static void chain(Vec3 from, Vec3 to, PoseStack pose, MultiBufferSource buffer, int light) {
        Vec3 line = to.subtract(from);
        double length = line.length();
        if (length < 0.001) return;
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(line.x, line.z)));
        pose.mulPose(Axis.XP.rotation((float) Math.atan2(Math.hypot(line.x, line.z), line.y)));
        for (double done = 0; done < length; done += 1) {
            float piece = (float) Math.min(1, length - done);
            pose.pushPose();
            pose.translate(0, done, 0);
            pose.scale(1, piece, 1);
            pose.translate(-0.5, 0, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.CHAIN.defaultBlockState(), pose, buffer,
                    light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AnchorBlockEntity anchor) {
        return new AABB(anchor.getBlockPos()).inflate(9);
    }
}
