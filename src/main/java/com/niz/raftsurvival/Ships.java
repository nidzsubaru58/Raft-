package com.niz.raftsurvival;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Turns the raft's blocks into a ShipEntity. */
public class Ships {
    private static final int MAX_BLOCKS = 30000;
    static final int WATER_LINE = 63;
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    public static void useWheel(ServerLevel level, BlockPos wheel, Player player) {
        if (player.isPassenger()) return;
        Set<BlockPos> blocks = scan(level, wheel);
        if (blocks == null) {
            say(player, "Kapal terlalu besar atau tersambung ke daratan");
            return;
        }
        long floaters = blocks.stream().filter(p -> level.getBlockState(p).is(RaftSurvival.FLOATER.get())).count();
        // iron is heavy: it counts three times towards the floater requirement
        int iron = (int) blocks.stream().filter(p -> level.getBlockState(p).is(RaftSurvival.IRON_HULL.get())).count();
        int weight = blocks.size() + 2 * iron;
        int damage = level.getBlockState(wheel).getValue(SteeringWheelBlock.DAMAGE);
        boolean sinking = floaters < floatersNeeded(weight) || damage >= 10;
        int sunk = level.getBlockState(wheel).getValue(SteeringWheelBlock.SUNK);

        ShipEntity ship = new ShipEntity(RaftSurvival.SHIP.get(), level);
        float yaw = player.getDirection().toYRot();
        ship.moveTo(wheel.getX() + 0.5, wheel.getY(), wheel.getZ() + 0.5, yaw, 0);
        List<BlockPos> order = new ArrayList<>(blocks);
        order.sort(Comparator.comparingInt((BlockPos p) -> p.getY()));
        Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        Map<BlockPos, CompoundTag> data = new HashMap<>();
        for (BlockPos p : order) {
            BlockPos rel = p.subtract(wheel);
            states.put(rel, level.getBlockState(p));
            BlockEntity be = level.getBlockEntity(p);
            if (be != null) {
                data.put(rel, be.saveWithFullMetadata(level.registryAccess()));
                level.removeBlockEntity(p);
            }
        }
        ship.load(states, data, yaw);

        // remember who is standing on deck, before the blocks disappear
        AABB box = new AABB(wheel);
        for (BlockPos p : blocks) box = box.minmax(new AABB(p));
        List<LivingEntity> crew = level.getEntitiesOfClass(LivingEntity.class, box.expandTowards(0, 3, 0), e -> {
            BlockPos feet = e.blockPosition();
            return e != player && !e.isSpectator() && !e.isPassenger()
                    && (blocks.contains(feet) || blocks.contains(feet.below()) || blocks.contains(feet.below(2)));
        });
        ship.setDriver(player, Vec3.directionFromRotation(0, yaw).scale(-0.9));
        for (LivingEntity e : crew) ship.setOffset(e, e.position().subtract(ship.position()));
        for (BlockPos p : order) {
            level.setBlock(p, p.getY() < WATER_LINE ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), FLAGS);
        }
        ship.setFloating(wheel.getY() + sunk, sinking);
        ship.setDamage(damage * 10);
        level.addFreshEntity(ship);
        player.startRiding(ship, true);
        for (LivingEntity e : crew) e.startRiding(ship, true);
        say(player, damage >= 10 ? "Hull rosak teruk! Repair dengan Repair Hammer" : sinking ? "Kapal tenggelam! Floater " + floaters + "/" + floatersNeeded(weight)
                : "WASD untuk jalan, Shift untuk turun");
    }

    /** Only big ships need floaters: one per 100 blocks from 1000 blocks up. */
    static int floatersNeeded(int blocks) {
        return blocks < 1000 ? 0 : (blocks + 99) / 100;
    }

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    static boolean isOpen(BlockState state) {
        return state.isAir() || state.getBlock() instanceof LiquidBlock || state.canBeReplaced()
                || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT) || state.is(BlockTags.CORALS)
                || state.is(BlockTags.WALL_CORALS) || state.is(Blocks.SEA_PICKLE);
    }

    static boolean isLand(BlockState state) {
        return state.is(Blocks.BEDROCK) || state.is(Blocks.STONE) || state.is(Blocks.SAND) || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.MOSSY_STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS);
    }

    static Set<BlockPos> scan(ServerLevel level, BlockPos start) {
        Set<BlockPos> found = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        found.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (found.contains(next)) continue;
                BlockState state = level.getBlockState(next);
                if (isOpen(state)) continue;
                if (isLand(state)) return null;
                found.add(next);
                queue.add(next);
                if (found.size() > MAX_BLOCKS) return null;
            }
        }
        return found;
    }
}
