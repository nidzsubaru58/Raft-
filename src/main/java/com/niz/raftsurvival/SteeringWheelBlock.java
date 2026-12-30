package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class SteeringWheelBlock extends Block {
    public SteeringWheelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(SUNK, 0).setValue(DAMAGE, 0));
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    // hull damage in steps of 10%
    public static final IntegerProperty DAMAGE = IntegerProperty.create("damage", 0, 10);
    // how far an overloaded ship has sunk, so it can rise again
    public static final IntegerProperty SUNK = IntegerProperty.create("sunk", 0, 3);

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SUNK, DAMAGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(RaftSurvival.HAMMER.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) repair(level, pos, state, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** One hit repairs 10% and costs one plank. */
    static void repair(Level level, BlockPos pos, BlockState state, Player player) {
        int damage = state.getValue(DAMAGE);
        if (damage == 0) {
            player.displayClientMessage(Component.literal("Hull masih elok"), true);
            return;
        }
        if (!player.getAbilities().instabuild) {
            int slot = -1;
            for (int i = 0; i < player.getInventory().getContainerSize() && slot < 0; i++) {
                if (player.getInventory().getItem(i).is(ItemTags.PLANKS)) slot = i;
            }
            if (slot < 0) {
                player.displayClientMessage(Component.literal("Perlu papan untuk repair"), true);
                return;
            }
            player.getInventory().getItem(slot).shrink(1);
        }
        level.setBlockAndUpdate(pos, state.setValue(DAMAGE, damage - 1));
        player.displayClientMessage(Component.literal("Hull: " + (100 - (damage - 1) * 10) + "%"), true);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) HelmMenu.open(player, pos, null);
            else Ships.useWheel(server, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
