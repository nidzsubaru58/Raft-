package com.niz.raftsurvival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Draws moving waves over open sea near the camera. Only looks: the water blocks stay flat. */
public final class WaveRenderer {
    private static final int R = 32;
    private static final double TOP = Ships.WATER_LINE - 0.11;   // where the still surface is drawn
    static boolean on = true;

    private WaveRenderer() {}

    static float sea(ClientLevel level, float partialTick) {
        return Math.max(level.getThunderLevel(partialTick), level.getRainLevel(partialTick) * 0.35F);
    }

    /** Sea with air above it. */
    private static boolean open(ClientLevel level, BlockPos.MutableBlockPos p, int x, int z) {
        p.set(x, Ships.WATER_LINE - 1, z);
        if (!level.getFluidState(p).is(FluidTags.WATER)) return false;
        p.setY(Ships.WATER_LINE);
        return level.getBlockState(p).isAir();
    }

    /** 0 beside a ship, 1 well away from it, so that waves never wash through a deck. */
    private static double calm(ClientLevel level, double x, double z) {
        double calm = 1;
        for (ShipEntity ship : ShipEntity.on(level)) {
            double away = Math.hypot(x - ship.getX(), z - ship.getZ()) - ship.radius();
            calm = Math.min(calm, Mth.clamp((away - 1) / 6, 0, 1));
        }
        return calm;
    }

    static void render(RenderLevelStageEvent event) {
        if (!on || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Vec3 cam = event.getCamera().getPosition();
        if (level == null || event.getCamera().getFluidInCamera() != FogType.NONE || cam.y > TOP + 80) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float sea = sea(level, partial);
        double time = level.getGameTime() + (double) partial;
        int cx = Mth.floor(cam.x), cz = Mth.floor(cam.z);

        // one height per block corner, pinned to zero wherever it meets anything but open sea
        boolean[][] water = new boolean[R * 2 + 2][R * 2 + 2];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < water.length; i++) {
            for (int j = 0; j < water.length; j++) water[i][j] = open(level, p, cx - R - 1 + i, cz - R - 1 + j);
        }
        float[][] h = new float[R * 2 + 1][R * 2 + 1];
        for (int i = 0; i < h.length; i++) {
            for (int j = 0; j < h.length; j++) {
                if (!(water[i][j] && water[i + 1][j] && water[i][j + 1] && water[i + 1][j + 1])) continue;
                int x = cx - R + i, z = cz - R + j;
                double edge = Mth.clamp((R - Math.hypot(x - cam.x, z - cam.z)) / 8, 0, 1);
                if (edge <= 0) continue;
                h[i][j] = (float) (Waves.surface(x, z, time, sea) * edge * calm(level, x, z));
            }
        }

        TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.withDefaultNamespace("block/water_still"));
        BlockPos here = new BlockPos(cx, Ships.WATER_LINE, cz);
        int water0 = BiomeColors.getAverageWaterColor(level, here);
        int light = LevelRenderer.getLightColor(level, here);
        var buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer out = buffers.getBuffer(type);
        PoseStack pose = event.getPoseStack();
        int[][] corners = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int i = 0; i < h.length - 1; i++) {
            for (int j = 0; j < h.length - 1; j++) {
                if (h[i][j] + h[i + 1][j] + h[i][j + 1] + h[i + 1][j + 1] < 0.02F) continue;
                for (int[] c : corners) {
                    int a = i + c[0], b = j + c[1];
                    float y = h[a][b];
                    // foam on the crests of the taller waves
                    float foam = (float) Mth.clamp((y - 0.65 * Waves.bigHeight(sea)) / 0.35, 0, 1);
                    // a little darker on one face and lighter on the other, to show the shape
                    float slope = h[Math.min(a + 1, h.length - 1)][b] - h[Math.max(a - 1, 0)][b];
                    float shade = Mth.clamp(1 + slope * 0.45F, 0.65F, 1.3F);
                    int red = tint(water0 >> 16 & 255, shade, foam), green = tint(water0 >> 8 & 255, shade, foam),
                            blue = tint(water0 & 255, shade, foam);
                    int alpha = (int) (Mth.clamp(y * 2.5F, 0, 1) * (200 + 55 * foam));
                    out.addVertex(pose.last(), (float) (cx - R + a - cam.x), (float) (TOP + 0.02 + y - cam.y),
                                    (float) (cz - R + b - cam.z))
                            .setColor(red, green, blue, alpha)
                            .setUv(c[0] == 0 ? sprite.getU0() : sprite.getU1(), c[1] == 0 ? sprite.getV0() : sprite.getV1())
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, 1, 0);
                }
            }
        }
        buffers.endBatch(type);
    }

    private static int tint(int channel, float shade, float foam) {
        return (int) Mth.clamp(channel * shade * (1 - foam) + 255 * foam, 0, 255);
    }

    /** Spray blown off the big crests in rough weather. */
    static void spray() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (!on || level == null || mc.player == null || mc.isPaused()) return;
        float sea = sea(level, 1);
        if (sea < 0.3F) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        var random = level.random;
        for (int i = 0; i < 40; i++) {
            double x = mc.player.getX() + random.nextInt(49) - 24, z = mc.player.getZ() + random.nextInt(49) - 24;
            double y = Waves.surface(x, z, level.getGameTime(), sea) * calm(level, x, z);
            if (y < 0.65 * Waves.bigHeight(sea) || !open(level, p, Mth.floor(x), Mth.floor(z))) continue;
            level.addParticle(ParticleTypes.CLOUD, x, TOP + y, z, 0.02, 0.01, 0.01);
            level.addParticle(ParticleTypes.SPLASH, x, TOP + y + 0.1, z, 0, 0.1, 0);
        }
    }
}
