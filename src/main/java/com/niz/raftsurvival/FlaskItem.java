package com.niz.raftsurvival;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Rare ruin reward: water that never runs out, once every 30 seconds. */
public class FlaskItem extends Item {
    public FlaskItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Thirst.add(player, 6);
            player.getCooldowns().addCooldown(this, 600);
        }
        player.playSound(SoundEvents.GENERIC_DRINK, 1.0F, 1.0F);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
