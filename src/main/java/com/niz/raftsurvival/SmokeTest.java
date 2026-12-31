package com.niz.raftsurvival;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

/** For the build server only (RAFT_SMOKE=1): generates real Raft World chunks, reports, and stops. */
final class SmokeTest {
    private static final Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private SmokeTest() {}

    static void run(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            var level = server.overworld();
            if (!(level.getChunkSource().getGenerator() instanceof RaftGenerator generator)) {
                LOG.error("SMOKE FAIL not a raft world");
                return;
            }
            long seed = level.getSeed();
            if (seed != generator.seed()) LOG.error("SMOKE FAIL generator has the wrong seed");
            var island = WorldPlan.nearestIsland(seed, 0, 0);
            var houses = WorldBuild.houses(seed, island);
            var skulls = WorldBuild.skulls(seed, island);
            var marks = houses.isEmpty() ? skulls : houses;
            for (BlockPos p : marks) level.getChunk(p.getX() >> 4, p.getZ() >> 4);
            boolean built = marks.stream().allMatch(p -> !level.getBlockState(p).isAir());
            boolean ships = true;
            for (boolean wreck : new boolean[] {false, true}) {
                var ship = WorldPlan.nearestShip(seed, 0, 0, wreck);
                int wood = 0;
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) level.getChunk((ship.x() >> 4) + x, (ship.z() >> 4) + z);
                }
                int base = wreck ? WorldPlan.floor(seed, ship.x(), ship.z()) : 61;
                for (BlockPos p : BlockPos.betweenClosed(ship.x() - 16, base - 6, ship.z() - 16,
                        ship.x() + 16, base + 12, ship.z() + 16)) {
                    var state = level.getBlockState(p);
                    if (state.is(net.minecraft.tags.BlockTags.PLANKS)) wood++;
                }
                LOG.info("SMOKE ship wreck={} planks={}", wreck, wood);
                ships &= wood > 20;
            }
            boolean water = level.getBlockState(new BlockPos(0, 30, 0)).is(Blocks.WATER);
            LOG.info("SMOKE island variant={} marks={} built={} water={}", island.variant(), marks.size(), built, water);
            WorldPlan.Island lived = null, empty = null;
            for (int r = 0; r < 8 && (lived == null || empty == null); r++) {
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        var found = WorldPlan.island(seed, x, z);
                        if (found == null || Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                        if (found.inhabited() && lived == null) lived = found;
                        if (!found.inhabited() && empty == null) empty = found;
                    }
                }
            }
            shot(level, "rumah", lived.x(), lived.z(), (int) (lived.radius() * 1.2), 60);
            shot(level, "kosong", empty.x(), empty.z(), (int) (empty.radius() * 1.2), 60);
            for (boolean wreck : new boolean[] {false, true}) {
                var ship = WorldPlan.nearestShip(seed, 0, 0, wreck);
                int base = wreck ? WorldPlan.floor(seed, ship.x(), ship.z()) : 61;
                shot(level, wreck ? "karam" : "kapal", ship.x(), ship.z(), 18, wreck ? base - 1 : base);
            }
            if (built && ships && water && !marks.isEmpty()) LOG.info("SMOKE OK");
            else LOG.error("SMOKE FAIL something is missing");
        } catch (Exception e) {
            LOG.error("SMOKE FAIL", e);
        } finally {
            server.halt(false);
        }
    }

    /** Logs the exposed blocks of a square, packed, so that they can be drawn outside the game. */
    private static void shot(net.minecraft.server.level.ServerLevel level, String name, int cx, int cz, int half, int low)
            throws java.io.IOException {
        for (int x = (cx - half) >> 4; x <= (cx + half) >> 4; x++) {
            for (int z = (cz - half) >> 4; z <= (cz + half) >> 4; z++) level.getChunk(x, z);
        }
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.PrintStream(new java.util.zip.GZIPOutputStream(bytes))) {
            for (BlockPos p : BlockPos.betweenClosed(cx - half, low, cz - half, cx + half, 110, cz + half)) {
                var state = level.getBlockState(p);
                if (state.isAir() || state.is(Blocks.WATER)) continue;
                boolean seen = false;
                for (var d : new net.minecraft.core.Direction[] {net.minecraft.core.Direction.UP,
                        net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.EAST}) {
                    var next = level.getBlockState(p.relative(d));
                    seen |= !next.canOcclude();
                }
                if (seen) out.println((p.getX() - cx) + " " + p.getY() + " " + (p.getZ() - cz) + " "
                        + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
            }
        }
        String text = java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
        for (int i = 0; i * 3000 < text.length(); i++) {
            LOG.info("SHOT {} {}", name, text.substring(i * 3000, Math.min(text.length(), (i + 1) * 3000)));
        }
    }
}
