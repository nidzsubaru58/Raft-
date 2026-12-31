package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Finding islands and wrecks: the sextant gives a fix, the spyglass sights what is ahead. */
public final class Nav {
    static final TagKey<Structure> ISLANDS = tag("islands"), WRECKS = tag("wrecks");
    private static final String[] POINTS = {"Utara", "Timur Laut", "Timur", "Tenggara",
            "Selatan", "Barat Daya", "Barat", "Barat Laut"};
    private static final int SEARCH = 64;   // chunks

    private Nav() {}

    private static TagKey<Structure> tag(String name) {
        return TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, name));
    }

    /** 0 is north, 90 is east. */
    static float bearing(double dx, double dz) {
        return (float) Mth.positiveModulo(Math.toDegrees(Math.atan2(dx, -dz)), 360.0);
    }

    static String point(float bearing) {
        return POINTS[Math.floorMod(Math.round(bearing / 45), 8)];
    }

    private static BlockPos find(ServerPlayer player, TagKey<Structure> what) {
        var level = player.serverLevel();
        // the ocean generator knows where its own islands and wrecks are
        if (level.getChunkSource().getGenerator() instanceof RaftGenerator) {
            int x = player.getBlockX(), z = player.getBlockZ();
            if (what == ISLANDS) {
                var island = WorldPlan.nearestIsland(level.getSeed(), x, z);
                return island == null ? null : new BlockPos(island.x(), 63, island.z());
            }
            var wreck = WorldPlan.nearestShip(level.getSeed(), x, z, true);
            return wreck == null ? null : new BlockPos(wreck.x(), 63, wreck.z());
        }
        return level.findNearestMapStructure(what, player.blockPosition(), SEARCH, false);
    }

    private static String describe(ServerPlayer player, BlockPos at) {
        double dx = at.getX() - player.getX(), dz = at.getZ() - player.getZ();
        float bearing = bearing(dx, dz);
        return point(bearing) + " (" + Math.round(bearing) + "\u00B0) " + Math.round(Math.hypot(dx, dz)) + "m";
    }

    static void sextant(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("Sextant: X " + player.getBlockX() + "  Z " + player.getBlockZ()
                + "  menghala " + point(bearing(player.getLookAngle().x, player.getLookAngle().z))));
        report(player, "Pulau", ISLANDS, false);
        report(player, "Kapal karam", WRECKS, true);
    }

    private static void report(ServerPlayer player, String name, TagKey<Structure> what, boolean wreck) {
        BlockPos at = find(player, what);
        player.sendSystemMessage(Component.literal(name + ": " + (at == null ? "tiada dalam jarak" : describe(player, at))));
        if (at != null) PacketDistributor.sendToPlayer(player, new NavPayload(wreck, at.asLong()));
    }

    /** Looking through a spyglass reports an island or wreck within 30 degrees of the view. */
    static void onSpyglass(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().is(Items.SPYGLASS)) return;
        long now = player.level().getGameTime();
        if (now - player.getPersistentData().getLong("raftsurvival_spied") < 40) return;
        player.getPersistentData().putLong("raftsurvival_spied", now);
        float view = bearing(player.getLookAngle().x, player.getLookAngle().z);
        StringBuilder seen = new StringBuilder();
        for (boolean wreck : new boolean[] {false, true}) {
            BlockPos at = find(player, wreck ? WRECKS : ISLANDS);
            if (at == null) continue;
            float to = bearing(at.getX() - player.getX(), at.getZ() - player.getZ());
            if (Math.abs(Mth.wrapDegrees(to - view)) > 30) continue;
            seen.append(seen.isEmpty() ? "Nampak " : ", ").append(wreck ? "kapal karam " : "pulau ")
                    .append(describe(player, at));
            PacketDistributor.sendToPlayer(player, new NavPayload(wreck, at.asLong()));
        }
        player.displayClientMessage(Component.literal(seen.isEmpty() ? "Tiada apa di arah ni" : seen.toString()), true);
    }
}
