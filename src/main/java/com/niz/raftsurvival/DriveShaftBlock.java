package com.niz.raftsurvival;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Carries engine power to propellers and pumps, and fuel from tanks to engines. */
public class DriveShaftBlock extends PipeBlock {
    public static final MapCodec<DriveShaftBlock> CODEC = simpleCodec(DriveShaftBlock::new);

    public DriveShaftBlock(Properties properties) {
        super(0.25F, properties);
        BlockState state = stateDefinition.any();
        for (Direction d : Direction.values()) state = state.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction d : Direction.values()) builder.add(PROPERTY_BY_DIRECTION.get(d));
    }

    static boolean connects(BlockState other, Direction towards) {
        if (other.getBlock() instanceof DriveShaftBlock || other.getBlock() instanceof EngineBlock
                || other.getBlock() instanceof FuelTankBlock || other.getBlock() instanceof BilgePumpBlock) return true;
        return other.getBlock() instanceof PropellerBlock && other.getValue(PropellerBlock.FACING) == towards;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        BlockGetter level = context.getLevel();
        for (Direction d : Direction.values()) {
            BlockState other = level.getBlockState(context.getClickedPos().relative(d));
            state = state.setValue(PROPERTY_BY_DIRECTION.get(d), connects(other, d));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction d, BlockState other, LevelAccessor level,
                                     BlockPos pos, BlockPos otherPos) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(d), connects(other, d));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = state;
        for (Direction d : Direction.values()) {
            result = result.setValue(PROPERTY_BY_DIRECTION.get(rotation.rotate(d)), state.getValue(PROPERTY_BY_DIRECTION.get(d)));
        }
        return result;
    }
}
