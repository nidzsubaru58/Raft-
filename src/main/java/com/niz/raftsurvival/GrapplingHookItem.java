package com.niz.raftsurvival;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Right click towards floating things to drag them in from far away. */
public class GrapplingHookItem extends Item {
    static final double RANGE = 24;

    public GrapplingHookItem(Properties properties) { super(properties); }

    /** The floating thing closest to where the player is looking. */
    static Flotsam aim(Level level, Player player) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        Flotsam best = null;
        double closest = 2.0;   // how far off the line of sight it may be, in blocks
        for (Flotsam f : level.getEntitiesOfClass(Flotsam.class, player.getBoundingBox().inflate(RANGE))) {
            Vec3 to = f.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look);
            if (along <= 0 || along > RANGE) continue;
            double off = to.subtract(look.scale(along)).length();
            if (off < closest) {
                closest = off;
                best = f;
            }
        }
        return best;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.7F, 0.7F);
            Flotsam found = aim(level, player);
            if (found == null) {
                player.displayClientMessage(Component.literal("Takde apa nak dicangkuk"), true);
            } else {
                found.hook(player);
                stack.hurtAndBreak(1, player, Player.getSlotForHand(hand));
            }
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
