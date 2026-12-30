package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Tie it to a winch with rope; the winch (or the anchor itself) lets it down and hauls it up. */
public class AnchorBlock extends Block implements EntityBlock {
    public static final BooleanProperty TIED = BooleanProperty.create("tied");
    public static final BooleanProperty DROPPED = BooleanProperty.create("dropped");
    // where the winch is, shifted so the values are never negative
    public static final IntegerProperty DX = IntegerProperty.create("dx", 0, 12);
    public static final IntegerProperty DY = IntegerProperty.create("dy", 0, 6);
    public static final IntegerProperty DZ = IntegerProperty.create("dz", 0, 12);

    public AnchorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIED, false).setValue(DROPPED, false)
                .setValue(DX, 6).setValue(DY, 3).setValue(DZ, 6));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIED, DROPPED, DX, DY, DZ);
    }

    static BlockPos winch(BlockState state) {
        return new BlockPos(state.getValue(DX) - 6, state.getValue(DY) - 3, state.getValue(DZ) - 6);
    }

    static boolean inReach(BlockPos offset) {
        return Math.abs(offset.getX()) <= 6 && Math.abs(offset.getY()) <= 3 && Math.abs(offset.getZ()) <= 6;
    }

    static BlockState tie(BlockState state, BlockPos offset) {
        return state.setValue(TIED, true).setValue(DX, offset.getX() + 6).setValue(DY, offset.getY() + 3)
                .setValue(DZ, offset.getZ() + 6);
    }

    /** Tied to a winch that has its crank. */
    static boolean ready(java.util.function.Function<BlockPos, BlockState> blocks, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof AnchorBlock) || !state.getValue(TIED)) return false;
        BlockState winch = blocks.apply(pos.offset(winch(state)));
        return winch != null && winch.getBlock() instanceof WinchBlock && winch.getValue(WinchBlock.CRANK);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockPos turned = winch(state).rotate(rotation);
        return state.getValue(TIED) ? tie(state, turned) : state;
    }

    /** Always drawn by the renderer, so it can move smoothly. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnchorBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof RopeItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        boolean drop = !player.isShiftKeyDown();
        if (!state.getValue(TIED)) {
            say(player, "Ikat tali dari anchor ke Win Tali dulu");
        } else if (!ready(level::getBlockState, pos, state)) {
            say(player, "Perlu Win Tali yang ada Engkol");
        } else {
            level.setBlockAndUpdate(pos, state.setValue(DROPPED, drop));
            WinchBlock.sound(level, pos);
            say(player, drop ? "Anchor dijatuhkan" : "Anchor ditarik balik");
        }
        return InteractionResult.CONSUME;
    }

    static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity be, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, be, tool);
        if (state.getValue(TIED)) popResource(level, pos, new ItemStack(RaftSurvival.ROPE.get()));
    }
}
