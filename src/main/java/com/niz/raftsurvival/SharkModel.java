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
    private final ModelPart root, tail;

    public SharkModel(ModelPart root) {
        this.root = root;
        this.tail = root.getChild("tail");
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        // model space: y 24 is the feet, and the snout points to -z
        parts.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5, 14, -11, 10, 8, 22)
                .texOffs(0, 32).addBox(-4, 21.5F, -10, 8, 1, 20)
                .texOffs(0, 0).addBox(-3.5F, 16, -17, 7, 5, 6)
                .texOffs(100, 0).addBox(-4, 16, -15, 1, 1, 1)
                .texOffs(100, 0).addBox(3, 16, -15, 1, 1, 1)
                .texOffs(0, 0).addBox(-1, 7, -3, 2, 7, 6)
                .texOffs(0, 0).addBox(-12, 20, -5, 7, 1, 5)
                .texOffs(0, 0).addBox(5, 20, -5, 7, 1, 5), PartPose.ZERO);
        parts.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5F, -2, 0, 5, 5, 9)
                .texOffs(0, 0).addBox(-1, -9, 7, 2, 17, 4), PartPose.offset(0, 17, 11));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(Shark shark, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        tail.yRot = Mth.sin(age * 0.35F) * 0.5F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(pose, buffer, light, overlay, color);
    }
}
