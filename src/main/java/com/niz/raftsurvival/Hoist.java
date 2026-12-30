package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** How far one anchor has been let down, in blocks. Used for drawing. */
final class Hoist {
    static final int CHAIN = 64;
    private static final float SPEED = 0.25F;   // blocks per tick

    private float sunk = -1, drawn;

    /** Moves towards the bottom (or back up) and returns the depth to draw at. */
    float step(boolean dropped, float floor, float now) {
        float target = dropped ? floor : 0;
        if (sunk < 0) sunk = target;
        else sunk = Mth.approach(sunk, target, Math.max(0, now - drawn) * SPEED);
        drawn = now;
        return sunk;
    }

    float depth() { return Math.max(0, sunk); }

    /** Distance from the underside of an anchor at (x, y, z) to the first solid block under it. */
    static float floor(BlockGetter level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 0.01, z).mutable();
        for (int i = 0; i < CHAIN; i++) {
            pos.move(0, -1, 0);
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                return (float) Mth.clamp(y - (pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y)), 0, CHAIN);
            }
        }
        return CHAIN;
    }
}
