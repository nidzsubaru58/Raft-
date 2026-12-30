package com.niz.raftsurvival;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Hold right click to wind up, let go to throw. Right click again to pull it in early. */
public class GrapplingHookItem extends Item {
    public GrapplingHookItem(Properties properties) { super(properties); }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.SPEAR; }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        HookEntity out = HookEntity.of(player);
        if (out != null) {
            if (!level.isClientSide) out.recall();
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide || !(entity instanceof Player player) || HookEntity.of(player) != null) return;
        // a full wind up takes one second
        float power = Math.min(1, (getUseDuration(stack, entity) - timeLeft) / 20.0F);
        HookEntity hook = new HookEntity(RaftSurvival.HOOK_ENTITY.get(), level);
        hook.launch(player, power);
        level.addFreshEntity(hook);
        level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.7F, 0.7F);
        player.swing(player.getUsedItemHand(), true);
        stack.hurtAndBreak(1, player, Player.getSlotForHand(player.getUsedItemHand()));
    }
}
