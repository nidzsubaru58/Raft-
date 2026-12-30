package com.niz.raftsurvival;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The sea current: rafts move with it, and crates and rubbish float past. */
public class Drift {
    private static final int RAFT_PERIOD = 100;     // one block every 5 seconds
    private static final int MAX_RAFT = 400;

    /** Turns slowly: a new direction every 5 minutes. */
    static net.minecraft.core.Direction current(long time) {
        return net.minecraft.core.Direction.from2DDataValue((int) (time / 6000 % 4));
    }

    static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource)) return;
        long time = level.getGameTime();
        if (time % RAFT_PERIOD == 0) {
            Set<BlockPos> moved = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                if (player.isPassenger() || player.isSpectator()) continue;
                BlockPos under = player.getOnPos();
                if (moved.contains(under) || !level.getBiome(under).is(BiomeTags.IS_OCEAN)) continue;
                moved.addAll(shift(level, under, current(time)));
            }
        }
        if (time % 60 == 0) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && level.getBiome(player.blockPosition()).is(BiomeTags.IS_OCEAN)) spawn(level, player);
            }
        }
    }

    /** Moves the floating structure containing start by one block. Returns where it now is, or nothing. */
    static Set<BlockPos> shift(ServerLevel level, BlockPos start, net.minecraft.core.Direction way) {
        if (Ships.isOpen(level.getBlockState(start))) return Set.of();
        Set<BlockPos> blocks = Ships.scan(level, start);
        if (blocks == null || blocks.size() > MAX_RAFT) return Set.of();
        int bottom = blocks.stream().mapToInt(BlockPos::getY).min().orElse(0);
        if (bottom < Ships.WATER_LINE - 2 || bottom > Ships.WATER_LINE) return Set.of(); // not floating
        for (BlockPos p : blocks) {
            BlockState there = level.getBlockState(p);
            if (there.getBlock() instanceof AnchorBlock && there.getValue(AnchorBlock.DROPPED)) return Set.of();
            BlockPos to = p.relative(way);
            if (!level.isLoaded(to) || !blocks.contains(to) && !Ships.isOpen(level.getBlockState(to))) return Set.of();
        }

        AABB box = new AABB(start);
        for (BlockPos p : blocks) box = box.minmax(new AABB(p));
        List<Entity> riders = level.getEntities((Entity) null, box.expandTowards(0, 2, 0),
                e -> !e.isPassenger() && !(e instanceof Flotsam)
                        && (blocks.contains(e.getOnPos()) || blocks.contains(e.blockPosition().below())));

        Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        Map<BlockPos, CompoundTag> data = new HashMap<>();
        blocks.stream().sorted(Comparator.comparingInt((BlockPos p) -> p.getY())).forEach(p -> {
            states.put(p, level.getBlockState(p));
            BlockEntity be = level.getBlockEntity(p);
            if (be != null) {
                data.put(p, be.saveWithFullMetadata(level.registryAccess()));
                level.removeBlockEntity(p);
            }
        });
        states.keySet().forEach(p -> level.setBlock(p,
                p.getY() < Ships.WATER_LINE ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Ships.FLAGS));
        Set<BlockPos> result = new HashSet<>();
        states.forEach((p, state) -> {
            BlockPos to = p.relative(way);
            level.setBlock(to, state, Ships.FLAGS);
            BlockEntity be = level.getBlockEntity(to);
            if (be != null && data.containsKey(p)) be.loadWithComponents(data.get(p), level.registryAccess());
            result.add(to);
        });
        for (Entity e : riders) e.teleportRelative(way.getStepX(), 0, way.getStepZ());
        return result;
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
