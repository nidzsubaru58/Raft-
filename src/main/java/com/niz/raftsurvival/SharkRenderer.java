package com.niz.raftsurvival;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SharkRenderer extends MobRenderer<Shark, SharkModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "textures/entity/shark.png");

    public SharkRenderer(EntityRendererProvider.Context context) {
        super(context, new SharkModel(context.bakeLayer(SharkModel.LAYER)), 0.7F);
    }

    @Override
    public ResourceLocation getTextureLocation(Shark shark) {
        return TEXTURE;
    }
}
