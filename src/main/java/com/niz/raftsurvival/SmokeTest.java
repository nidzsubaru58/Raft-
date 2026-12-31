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
            var sets = level.getChunkSource().getGeneratorState().possibleStructureSets().stream()
                    .map(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("?")).toList();
            LOG.info("SMOKE structure sets {}", sets);
            boolean open = sets.contains("minecraft:shipwrecks") && sets.contains("minecraft:ocean_ruins")
                    && !sets.contains("minecraft:ocean_monuments");
            var ground = level.getBiome(marks.isEmpty() ? BlockPos.ZERO : marks.get(0));
            boolean land = !ground.is(net.minecraft.tags.BiomeTags.IS_OCEAN)
                    && level.getBiome(new BlockPos(0, 62, 0)).is(net.minecraft.tags.BiomeTags.IS_OCEAN)
                    && sets.contains("minecraft:villages");
            LOG.info("SMOKE island biome {} land={}", ground.unwrapKey().orElse(null), land);
            if (built && ships && water && open && land && !marks.isEmpty()) LOG.info("SMOKE OK");
            else LOG.error("SMOKE FAIL something is missing");
        } catch (Exception e) {
            LOG.error("SMOKE FAIL", e);
        } finally {
            server.halt(false);
        }
    }
}
