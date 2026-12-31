package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The sea current: rafts move with it, and crates and rubbish float past. */
public class Drift {
    /** Turns slowly: a new direction every 5 minutes. */
    static net.minecraft.core.Direction current(long time) {
        return net.minecraft.core.Direction.from2DDataValue((int) (time / 6000 % 4));
    }

    static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource)) return;
        long time = level.getGameTime();
        if (time % 600 == 0) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && level.getBiome(player.blockPosition()).is(BiomeTags.IS_OCEAN)) Shark.trySpawn(level, player);
            }
        }
        if (time % 60 == 0) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && level.getBiome(player.blockPosition()).is(BiomeTags.IS_OCEAN)) spawn(level, player);
            }
        }
    }

    /** Sends something floating towards the player from up-current. */
    private static void spawn(ServerLevel level, ServerPlayer player) {
        if (level.getEntitiesOfClass(Flotsam.class, player.getBoundingBox().inflate(40)).size() >= 6) return;
        var way = current(level.getGameTime());
        var side = way.getClockWise();
        int ahead = 14 + level.random.nextInt(14), across = level.random.nextInt(17) - 8;
        BlockPos at = new BlockPos(player.getBlockX() - way.getStepX() * ahead + side.getStepX() * across,
                Ships.WATER_LINE - 1, player.getBlockZ() - way.getStepZ() * ahead + side.getStepZ() * across);
        if (!level.isLoaded(at) || !level.getFluidState(at).isSource() || !level.getBlockState(at.above()).isAir()) return;
        Flotsam thing = new Flotsam(RaftSurvival.FLOTSAM.get(), level);
        thing.setPos(Vec3.atBottomCenterOf(at).add(0, 0.7, 0));
        thing.setItem(Flotsam.randomFind(level.random));
        level.addFreshEntity(thing);
    }
}
