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
            var home = island;
            for (int i = -3; i <= 3; i++) for (int k = -3; k <= 3; k++) {
                var other = WorldPlan.island(seed, i, k);
                if (other != null && other.inhabited()) home = other;
            }
            var hs = WorldBuild.houses(seed, home);
            if (!hs.isEmpty()) dump(level, "rumah", hs.get(0), 30, -4, 20);
            for (int i = -3; i <= 3; i++) for (int k = -3; k <= 3; k++) {
                var other = WorldPlan.island(seed, i, k);
                if (other != null && !WorldBuild.ruins(seed, other).isEmpty()) home = other;
            }
            var rs = WorldBuild.ruins(seed, home);
            if (!rs.isEmpty()) dump(level, "roboh", rs.get(0), 15, -4, 14);
            for (boolean wreck : new boolean[] {false, true}) {
                var ship = WorldPlan.nearestShip(seed, 0, 0, wreck);
                int y = wreck ? WorldPlan.floor(seed, ship.x(), ship.z()) : 59;
                dump(level, wreck ? "karam" : "kapal", new BlockPos(ship.x(), y, ship.z()), 34, wreck ? 0 : 0, 32);
            }
            boolean water = level.getBlockState(new BlockPos(0, 30, 0)).is(Blocks.WATER);
            LOG.info("SMOKE island variant={} marks={} built={} water={}", island.variant(), marks.size(), built, water);
            if (built && ships && water && !marks.isEmpty()) LOG.info("SMOKE OK");
            else LOG.error("SMOKE FAIL something is missing");
        } catch (Exception e) {
            LOG.error("SMOKE FAIL", e);
        } finally {
            server.halt(false);
        }
    }

    private static void dump(net.minecraft.server.level.ServerLevel level, String name, BlockPos mid, int reach, int low, int high) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.getChunk((mid.getX() >> 4) + x, (mid.getZ() >> 4) + z);
        StringBuilder out = new StringBuilder();
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-reach, low, -reach), mid.offset(reach, high, reach))) {
            var state = level.getBlockState(p);
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if (state.isAir() || id.equals("water")) continue;
            String extra = id.endsWith("stairs") ? "@" + state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getName() : "";
            out.append(p.getX() - mid.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ() - mid.getZ()).append(' ').append(id).append(extra).append('\n');
        }
        try {
            var bytes = new java.io.ByteArrayOutputStream();
            try (var zip = new java.util.zip.GZIPOutputStream(bytes)) { zip.write(out.toString().getBytes()); }
            String text = java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
            for (int i = 0; i < text.length(); i += 4000) LOG.info("SHOT {} {}", name, text.substring(i, Math.min(text.length(), i + 4000)));
        } catch (java.io.IOException e) {
            LOG.error("SMOKE FAIL dump", e);
        }
    }
}
