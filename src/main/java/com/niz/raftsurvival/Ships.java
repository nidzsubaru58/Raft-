package com.niz.raftsurvival;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Sailing works by shifting every block of the raft one step at a time. */
public class Ships {
    private static final int MAX_BLOCKS = 512;
    private static final int WATER_LINE = 63;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final List<Ship> ACTIVE = new ArrayList<>();

    private static class Ship {
        ServerLevel level;
        BlockPos wheel;
        Direction dir;
        Set<BlockPos> blocks;
        int timer;
        int steps;
    }

    public static void clear() {
        ACTIVE.clear();
    }

    public static void useWheel(ServerLevel level, BlockPos wheel, Player player) {
        for (Ship ship : ACTIVE) {
            if (ship.level == level && ship.blocks.contains(wheel)) {
                if (player.isShiftKeyDown()) {
                    ship.dir = player.getDirection();
                    say(player, "Arah: " + ship.dir.getName());
                } else {
                    ACTIVE.remove(ship);
                    say(player, "Kapal berhenti");
                }
                return;
            }
        }
        Set<BlockPos> blocks = scan(level, wheel);
        if (blocks == null) {
            say(player, "Kapal terlalu besar atau tersambung ke daratan");
            return;
        }
        long floaters = blocks.stream().filter(p -> level.getBlockState(p).is(RaftSurvival.FLOATER.get())).count();
        int needed = (blocks.size() + 7) / 8;
        if (floaters < needed) {
            say(player, "Kurang Floater: " + floaters + "/" + needed);
            return;
        }
        Ship ship = new Ship();
        ship.level = level;
        ship.wheel = wheel;
        ship.dir = player.getDirection();
        ship.blocks = blocks;
        ACTIVE.add(ship);
        say(player, "Berlayar ke " + ship.dir.getName());
    }

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private static boolean isOpen(BlockState state) {
        return state.isAir() || state.getBlock() instanceof LiquidBlock || state.canBeReplaced()
                || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT);
    }

    private static Set<BlockPos> scan(ServerLevel level, BlockPos start) {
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
                if (state.is(Blocks.BEDROCK)) return null;
                found.add(next);
                queue.add(next);
                if (found.size() > MAX_BLOCKS) return null;
            }
        }
        return found;
    }

    public static void tick(ServerLevel level) {
        for (Iterator<Ship> it = ACTIVE.iterator(); it.hasNext(); ) {
            Ship ship = it.next();
            if (ship.level != level) continue;
            if (!level.getBlockState(ship.wheel).is(RaftSurvival.WHEEL.get())) {
                it.remove();
                continue;
            }
            BlockPos engine = null;
            for (BlockPos p : ship.blocks) {
                BlockState s = level.getBlockState(p);
                if (s.is(RaftSurvival.ENGINE.get()) && s.getValue(EngineBlock.FUEL) > 0) {
                    engine = p;
                    break;
                }
            }
            if (++ship.timer < (engine != null ? 8 : 20)) continue;
            ship.timer = 0;
            // one oil unit lasts 40 blocks
            if (engine != null && ++ship.steps >= 40) {
                ship.steps = 0;
                BlockState s = level.getBlockState(engine);
                level.setBlock(engine, s.setValue(EngineBlock.FUEL, s.getValue(EngineBlock.FUEL) - 1), Block.UPDATE_CLIENTS);
            }
            if (!move(ship)) it.remove();
        }
    }

    private static boolean move(Ship ship) {
        ServerLevel level = ship.level;
        Direction dir = ship.dir;
        // drop blocks the player has broken, add blocks the player has placed
        Set<BlockPos> current = scan(level, ship.wheel);
        if (current == null) return false;
        ship.blocks = current;
        for (BlockPos p : current) {
            BlockPos to = p.relative(dir);
            if (!level.isLoaded(to)) return false;
            if (!current.contains(to) && !isOpen(level.getBlockState(to))) return false;
        }

        AABB box = null;
        for (BlockPos p : current) box = box == null ? new AABB(p) : box.minmax(new AABB(p));
        List<Entity> riders = level.getEntities((Entity) null, box.expandTowards(0, 3, 0), e -> {
            BlockPos feet = e.blockPosition();
            return current.contains(feet) || current.contains(feet.below()) || current.contains(feet.below(2));
        });

        List<BlockPos> order = new ArrayList<>(current);
        order.sort(Comparator.comparingInt((BlockPos p) -> p.getY()));
        Map<BlockPos, BlockState> states = new HashMap<>();
        Map<BlockPos, CompoundTag> data = new HashMap<>();
        for (BlockPos p : order) {
            states.put(p, level.getBlockState(p));
            BlockEntity be = level.getBlockEntity(p);
            if (be != null) {
                data.put(p, be.saveWithFullMetadata(level.registryAccess()));
                level.removeBlockEntity(p);
            }
        }
        for (BlockPos p : order) {
            BlockState behind = p.getY() < WATER_LINE ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
            level.setBlock(p, behind, FLAGS);
        }
        Set<BlockPos> moved = new HashSet<>();
        for (BlockPos p : order) {
            BlockPos to = p.relative(dir);
            level.setBlock(to, states.get(p), FLAGS);
            CompoundTag tag = data.get(p);
            BlockEntity be = level.getBlockEntity(to);
            if (tag != null && be != null) {
                be.loadWithComponents(tag, level.registryAccess());
                be.setChanged();
                level.sendBlockUpdated(to, states.get(p), states.get(p), Block.UPDATE_CLIENTS);
            }
            moved.add(to);
        }
        for (Entity e : riders) {
            double x = e.getX() + dir.getStepX();
            double z = e.getZ() + dir.getStepZ();
            if (e instanceof ServerPlayer sp) {
                sp.connection.teleport(x, sp.getY(), z, sp.getYRot(), sp.getXRot(), RelativeMovement.ALL);
            } else {
                e.teleportTo(x, e.getY(), z);
            }
        }
        ship.blocks = moved;
        ship.wheel = ship.wheel.relative(dir);
        return true;
    }
}
