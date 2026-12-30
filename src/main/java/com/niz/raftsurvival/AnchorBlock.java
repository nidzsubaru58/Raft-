package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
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

/** Tie it to a fence with rope, then right click to drop and shift right click to haul up. */
public class AnchorBlock extends Block implements EntityBlock {
    public static final BooleanProperty TIED = BooleanProperty.create("tied");
    public static final BooleanProperty DROPPED = BooleanProperty.create("dropped");
    // where the fence is, shifted so the values are never negative
    public static final IntegerProperty DX = IntegerProperty.create("dx", 0, 8);
    public static final IntegerProperty DY = IntegerProperty.create("dy", 0, 4);
    public static final IntegerProperty DZ = IntegerProperty.create("dz", 0, 8);

    public AnchorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIED, false).setValue(DROPPED, false)
                .setValue(DX, 4).setValue(DY, 2).setValue(DZ, 4));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIED, DROPPED, DX, DY, DZ);
    }

    static BlockPos fence(BlockState state) {
        return new BlockPos(state.getValue(DX) - 4, state.getValue(DY) - 2, state.getValue(DZ) - 4);
    }

    static boolean inReach(BlockPos offset) {
        return Math.abs(offset.getX()) <= 4 && Math.abs(offset.getY()) <= 2 && Math.abs(offset.getZ()) <= 4;
    }

    static BlockState tie(BlockState state, BlockPos offset) {
        return state.setValue(TIED, true).setValue(DX, offset.getX() + 4).setValue(DY, offset.getY() + 2)
                .setValue(DZ, offset.getZ() + 4);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockPos turned = fence(state).rotate(rotation);
        return state.getValue(TIED) ? tie(state, turned) : state;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(DROPPED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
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
            say(player, "Ikat tali dari anchor ke pagar dulu");
        } else if (drop && !level.getBlockState(pos.offset(fence(state))).is(BlockTags.FENCES)) {
            say(player, "Tali tak bersangkut pada pagar");
        } else {
            level.setBlockAndUpdate(pos, state.setValue(DROPPED, drop));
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
