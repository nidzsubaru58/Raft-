package com.niz.raftsurvival;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** What drive pipes join together, in the world or aboard a ship. */
public final class Pipes {
    static final int FEED = 8;            // each engine is kept topped up to this many of each fuel
    private static final int LIMIT = 4096;

    private Pipes() {}

    /** Everything touching the starting blocks, directly or through drive pipes. */
    static Set<BlockPos> reach(Function<BlockPos, BlockState> blocks, Collection<BlockPos> starts) {
        Set<BlockPos> seen = new HashSet<>(starts);
        Set<BlockPos> found = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>(starts);
        while (!queue.isEmpty() && seen.size() < LIMIT) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                BlockState state = blocks.apply(n);
                if (state == null || !seen.add(n)) continue;
                if (state.getBlock() instanceof DriveShaftBlock) queue.add(n);
                else found.add(n);
            }
        }
        return found;
    }

    /** Moves fuel from a tank into an engine (slot 0 Oil, slot 1 coal). True if anything moved. */
    static boolean feed(NonNullList<ItemStack> tank, NonNullList<ItemStack> engine) {
        boolean moved = false;
        for (int slot = 0; slot < 2; slot++) {
            ItemStack there = engine.get(slot);
            for (ItemStack stack : tank) {
                if (there.getCount() >= FEED) break;
                if (!(slot == 0 ? EngineMenu.isOil(stack) : EngineMenu.isCoal(stack))) continue;
                if (there.isEmpty()) {
                    there = stack.split(FEED);
                    engine.set(slot, there);
                } else if (ItemStack.isSameItemSameComponents(there, stack)) {
                    int count = Math.min(FEED - there.getCount(), stack.getCount());
                    there.grow(count);
                    stack.shrink(count);
                } else {
                    continue;
                }
                moved = true;
            }
        }
        return moved;
    }
}
