package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A spinning hook on the end of a sagging rope. */
public class HookRenderer extends EntityRenderer<HookEntity> {
    public HookRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(HookEntity hook, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees((hook.tickCount + partialTick) * 25));
        Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(RaftSurvival.HOOK.get()),
                ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffer, hook.level(), hook.getId());
        pose.popPose();
        Player owner = hook.owner();
        if (owner != null) rope(hook, owner, partialTick, pose, buffer);
        super.render(hook, yaw, partialTick, pose, buffer, light);
    }

    private static void rope(HookEntity hook, Player owner, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        Vec3 look = owner.getViewVector(partialTick);
        float body = Mth.lerp(partialTick, owner.yBodyRotO, owner.yBodyRot);
        Vec3 side = Vec3.directionFromRotation(0, body + 90).scale(owner.getMainArm() == HumanoidArm.RIGHT ? 0.35 : -0.35);
        Vec3 hand = owner.getEyePosition(partialTick).add(side).add(look.scale(0.4)).add(0, -0.45, 0);
        Vec3 from = hand.subtract(hook.getPosition(partialTick));
        double sag = Math.min(1.2, from.length() * 0.06);
        VertexConsumer lines = buffer.getBuffer(RenderType.lines());
        for (int strand = -1; strand <= 1; strand++) {
            Vec3 shift = new Vec3(0, strand * 0.012, 0);
            Vec3 last = from.add(shift);
            for (int i = 1; i <= 16; i++) {
                double t = i / 16.0;
                Vec3 next = from.scale(1 - t).add(shift).add(0, -sag * 4 * t * (1 - t), 0);
                Vec3 n = next.subtract(last).normalize();
                int color = i % 2 == 0 ? 0xFFC9A66B : 0xFF8F7346;
                for (Vec3 v : new Vec3[] {last, next}) {
                    lines.addVertex(pose.last(), (float) v.x, (float) v.y, (float) v.z).setColor(color)
                            .setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
                }
                last = next;
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(HookEntity hook) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
