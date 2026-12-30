package com.niz.raftsurvival;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Water bar: 20 points, only in Raft World. */
public final class Thirst {
    public static final int MAX = 20;

    private Thirst() {}

    public static int get(Player player) { return player.getData(RaftSurvival.THIRST); }

    public static void add(Player player, int amount) {
        player.setData(RaftSurvival.THIRST, Math.max(0, Math.min(MAX, get(player) + amount)));
    }

    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean raftWorld = player.server.overworld().getChunkSource().getGenerator() instanceof FlatLevelSource;
        boolean survival = !player.isCreative() && !player.isSpectator();
        if (raftWorld && survival && player.isAlive()) update(player, player.tickCount);
        if (player.tickCount % 20 == 0) {
            PacketDistributor.sendToPlayer(player, new ThirstPayload(raftWorld && survival ? get(player) : -1));
        }
    }

    /** One tick of getting thirsty and suffering from it. */
    static void update(Player player, int tick) {
        if (player.level().getDifficulty() == Difficulty.PEACEFUL) {
            if (tick % 40 == 0) add(player, 1);
            return;
        }
        // one point a minute, twice as fast while sprinting or swimming
        int interval = player.isSprinting() || player.isSwimming() ? 600 : 1200;
        if (tick % interval == 0) add(player, -1);
        int water = get(player);
        if (water <= 6 && tick % 40 == 0) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false));
        if (water == 0 && tick % 80 == 0) player.hurt(player.damageSources().dryOut(), 1.0F);
    }

    static void onDrink(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide) add(player, value(event.getItem()));
    }

    static int value(ItemStack stack) {
        if (stack.is(RaftSurvival.FRESH_WATER.get())) return 8;
        if (stack.is(Items.POTION)
                && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) return 3;
        if (stack.is(Items.MELON_SLICE) || stack.is(Items.MILK_BUCKET)) return 3;
        return 0;
    }
}
