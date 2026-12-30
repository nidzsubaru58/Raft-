package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A 2x2 net, one block high. FACING names the corner a part sits in
 * (north = north-west, east = north-east, south = south-east, west = south-west),
 * so rotating the block keeps the four parts together. Only MAIN holds the inventory.
 */
public class FishingNetBlock extends MachineBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty MAIN = BooleanProperty.create("main");

    public FishingNetBlock(Properties properties) {
        super(properties, MachineKind.FISHING_NET);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MAIN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MAIN);
    }

    /** The north-west block of the net that this part belongs to. */
    static BlockPos origin(BlockPos pos, BlockState state) {
        return switch (state.getValue(FACING)) {
            case EAST -> pos.west();
            case SOUTH -> pos.west().north();
            case WEST -> pos.north();
            default -> pos;
        };
    }

    private BlockPos mainPos(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos nw = origin(pos, state);
        for (BlockPos p : new BlockPos[] {nw, nw.east(), nw.south(), nw.east().south()}) {
            BlockState part = level.getBlockState(p);
            if (part.is(this) && part.getValue(MAIN)) return p;
        }
        return pos;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(0, 0, 0, 16, 16, 16);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos nw = context.getClickedPos();
        for (BlockPos p : new BlockPos[] {nw.east(), nw.south(), nw.east().south()}) {
            if (!context.getLevel().getBlockState(p).canBeReplaced(context)) return null;
        }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        BlockState part = state.setValue(MAIN, false);
        level.setBlockAndUpdate(pos.east(), part.setValue(FACING, Direction.EAST));
        level.setBlockAndUpdate(pos.east().south(), part.setValue(FACING, Direction.SOUTH));
        level.setBlockAndUpdate(pos.south(), part.setValue(FACING, Direction.WEST));
    }

    /** Losing any part takes the whole net with it. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        Direction corner = state.getValue(FACING);
        Direction expected = null;
        if (direction == corner.getClockWise()) expected = corner.getClockWise();
        else if (direction == corner.getOpposite()) expected = corner.getCounterClockWise();
        if (expected != null && !(neighbour.is(this) && neighbour.getValue(FACING) == expected)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // creative players should not get a drop from the main part
        if (!level.isClientSide && player.isCreative() && !state.getValue(MAIN)) {
            BlockPos main = mainPos(level, pos, state);
            if (!main.equals(pos)) level.setBlock(main, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(MAIN) ? super.newBlockEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos main = mainPos(level, pos, state);
        return super.useWithoutItem(level.getBlockState(main), level, main, player, hit);
    }
}
