package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing: it only lets the rope be drawn. */
public class AnchorBlockEntity extends BlockEntity {
    float progress = -1, drawn;   // client only: how far down it has moved

    public AnchorBlockEntity(BlockPos pos, BlockState state) {
        super(RaftSurvival.ANCHOR_ENTITY.get(), pos, state);
    }
}
