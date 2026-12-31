package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SharkModel extends EntityModel<Shark> {
    static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "shark"), "main");
    private final ModelPart root, head, jaw, leftFin, rightFin, tail, tailEnd;

    public SharkModel(ModelPart root) {
        this.root = root;
        ModelPart body = root.getChild("body");
        head = body.getChild("head");
        jaw = head.getChild("jaw");
        leftFin = body.getChild("left_fin");
        rightFin = body.getChild("right_fin");
        tail = body.getChild("tail");
        tailEnd = tail.getChild("tail_end");
    }

    // model space: y 24 is the feet, and the snout points to -z
    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6, 11, -10, 12, 11, 18)
                .texOffs(60, 0).addBox(-5, 12, 8, 10, 9, 8)
                .texOffs(102, 29).addBox(-1, 8, -7, 2, 3, 10)
                .texOffs(30, 45).addBox(-1, 5, -3, 2, 3, 7)
                .texOffs(82, 56).addBox(-1, 2, 0, 2, 3, 4)
                .texOffs(94, 56).addBox(-1, 21, 10, 2, 2, 4),
                PartPose.offset(0, 0, 0));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-5, -4, -8, 10, 8, 8)
                .texOffs(0, 45).addBox(-4, -3, -15, 8, 4, 7)
                .texOffs(68, 45).addBox(-4, 1, -8, 8, 1, 8)
                .texOffs(54, 64).addBox(-3, -2, -16, 6, 2, 1)
                .texOffs(48, 64).addBox(-6, -2, -8, 1, 2, 2)
                .texOffs(48, 64).addBox(5, -2, -8, 1, 2, 2)
                .texOffs(68, 64).addBox(-4, 1, -14, 1, 2, 1)
                .texOffs(68, 64).addBox(-4, 1, -12, 1, 2, 1)
                .texOffs(68, 64).addBox(-4, 1, -10, 1, 2, 1)
                .texOffs(68, 64).addBox(-4, 1, -8, 1, 2, 1)
                .texOffs(68, 64).addBox(3, 1, -14, 1, 2, 1)
                .texOffs(68, 64).addBox(3, 1, -12, 1, 2, 1)
                .texOffs(68, 64).addBox(3, 1, -10, 1, 2, 1)
                .texOffs(68, 64).addBox(3, 1, -8, 1, 2, 1)
                .texOffs(68, 64).addBox(-3, 1, -15, 1, 2, 1)
                .texOffs(68, 64).addBox(-1, 1, -15, 1, 2, 1)
                .texOffs(68, 64).addBox(0, 1, -15, 1, 2, 1)
                .texOffs(68, 64).addBox(2, 1, -15, 1, 2, 1),
                PartPose.offset(0, 17, -10));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(36, 29).addBox(-4, 0, -11, 8, 3, 11)
                .texOffs(72, 64).addBox(-4, -1, -9, 1, 1, 1)
                .texOffs(72, 64).addBox(-4, -1, -7, 1, 1, 1)
                .texOffs(72, 64).addBox(-4, -1, -5, 1, 1, 1)
                .texOffs(72, 64).addBox(-4, -1, -3, 1, 1, 1)
                .texOffs(72, 64).addBox(3, -1, -9, 1, 1, 1)
                .texOffs(72, 64).addBox(3, -1, -7, 1, 1, 1)
                .texOffs(72, 64).addBox(3, -1, -5, 1, 1, 1)
                .texOffs(72, 64).addBox(3, -1, -3, 1, 1, 1)
                .texOffs(72, 64).addBox(-2, -1, -11, 1, 1, 1)
                .texOffs(72, 64).addBox(1, -1, -11, 1, 1, 1),
                PartPose.offset(0, 3, -2));
        PartDefinition leftFin = body.addOrReplaceChild("left_fin", CubeListBuilder.create()
                .texOffs(0, 56).addBox(0, 0, -1, 7, 1, 7)
                .texOffs(106, 56).addBox(7, 0, 3, 4, 1, 5),
                PartPose.offset(6, 20, -5));
        PartDefinition rightFin = body.addOrReplaceChild("right_fin", CubeListBuilder.create()
                .texOffs(28, 56).addBox(-7, 0, -1, 7, 1, 7)
                .texOffs(0, 64).addBox(-11, 0, 3, 4, 1, 5),
                PartPose.offset(-6, 20, -5));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(74, 29).addBox(-3, -3, 0, 6, 6, 8)
                .texOffs(38, 64).addBox(-1, -5, 2, 2, 2, 3),
                PartPose.offset(0, 17, 16));
        PartDefinition tailEnd = tail.addOrReplaceChild("tail_end", CubeListBuilder.create()
                .texOffs(48, 45).addBox(-2, -2, 0, 4, 4, 6)
                .texOffs(100, 45).addBox(-1, -6, 3, 2, 4, 5)
                .texOffs(56, 56).addBox(-1, -10, 6, 2, 4, 4)
                .texOffs(18, 64).addBox(-1, -13, 8, 2, 3, 3)
                .texOffs(68, 56).addBox(-1, 2, 3, 2, 3, 5)
                .texOffs(28, 64).addBox(-1, 5, 6, 2, 3, 3),
                PartPose.offset(0, 0, 8));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(Shark shark, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float beat = age * (shark.hunting() ? 0.6F : 0.3F);
        tail.yRot = Mth.sin(beat) * 0.3F;
        tailEnd.yRot = Mth.sin(beat - 0.9F) * 0.45F;
        head.yRot = Mth.sin(beat + 1.2F) * 0.08F;
        leftFin.zRot = 0.3F + Mth.sin(beat * 0.5F) * 0.12F;
        rightFin.zRot = -leftFin.zRot;

        // jaws: a little open, wider on the charge, and two hard snaps on a bite
        float bite = shark.biteTicks - (age - shark.tickCount);
        float snap = bite > 0 ? Math.abs(Mth.sin(bite * Mth.PI / 6)) : 0;
        jaw.xRot = bite > 0 ? snap * 0.9F : shark.hunting() ? 0.55F : 0.18F + Mth.sin(beat * 0.4F) * 0.06F;
        head.xRot = -snap * 0.2F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(pose, buffer, light, overlay, color);
    }
}
