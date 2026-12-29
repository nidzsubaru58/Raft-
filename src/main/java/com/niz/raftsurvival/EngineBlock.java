package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public class EngineBlock extends Block {
    public static final IntegerProperty FUEL = IntegerProperty.create("fuel", 0, 8);

    public EngineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FUEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FUEL);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(RaftSurvival.OIL.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        int fuel = state.getValue(FUEL);
        if (!level.isClientSide) {
            if (fuel < 8) {
                level.setBlockAndUpdate(pos, state.setValue(FUEL, fuel + 1));
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(Component.literal("Oil: " + (fuel + 1) + "/8"), true);
            } else {
                player.displayClientMessage(Component.literal("Tangki penuh"), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
