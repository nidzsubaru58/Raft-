package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Click an anchor, then a fence. */
public class RopeItem extends Item {
    public RopeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        ItemStack stack = context.getItemInHand();
        var player = context.getPlayer();
        if (player == null || !(state.getBlock() instanceof AnchorBlock) && !state.is(BlockTags.FENCES)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (state.getBlock() instanceof AnchorBlock) {
            if (state.getValue(AnchorBlock.TIED)) {
                AnchorBlock.say(player, "Anchor ni dah bertali");
            } else {
                tag.putLong("anchor", pos.asLong());
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                AnchorBlock.say(player, "Sekarang klik pagar");
            }
            return InteractionResult.CONSUME;
        }
        if (!tag.contains("anchor")) {
            AnchorBlock.say(player, "Klik anchor dulu, baru pagar");
            return InteractionResult.CONSUME;
        }
        BlockPos anchor = BlockPos.of(tag.getLong("anchor"));
        BlockPos offset = pos.subtract(anchor);
        BlockState there = level.getBlockState(anchor);
        if (!(there.getBlock() instanceof AnchorBlock) || there.getValue(AnchorBlock.TIED) || !AnchorBlock.inReach(offset)) {
            AnchorBlock.say(player, "Tali tak sampai (maksimum 4 blok)");
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            level.setBlockAndUpdate(anchor, AnchorBlock.tie(there, offset));
            stack.remove(DataComponents.CUSTOM_DATA);
            stack.consume(1, player);
            AnchorBlock.say(player, "Tali diikat. Klik kanan anchor untuk jatuhkan");
        }
        return InteractionResult.CONSUME;
    }
}
