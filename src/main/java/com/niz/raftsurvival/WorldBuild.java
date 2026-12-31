package com.niz.raftsurvival;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/** Puts trees, houses, skulls and ships into one chunk. Anything outside the box is left to its own chunk. */
final class WorldBuild {
    private static final int TREE_GRID = 7;
    private static final Block[] PLANKS = {Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS,
            Blocks.JUNGLE_PLANKS, Blocks.DARK_OAK_PLANKS};
    private static final Block[] LOGS = {Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG,
            Blocks.JUNGLE_LOG, Blocks.DARK_OAK_LOG};
    private static final Block[] FENCES = {Blocks.OAK_FENCE, Blocks.SPRUCE_FENCE, Blocks.BIRCH_FENCE,
            Blocks.JUNGLE_FENCE, Blocks.DARK_OAK_FENCE};

    private final WorldGenLevel level;
    private final BoundingBox box;
    private final long seed;

    WorldBuild(WorldGenLevel level, BoundingBox box, long seed) {
        this.level = level;
        this.box = box;
        this.seed = seed;
    }

    static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "chests/" + name));
    }

    private void set(BlockPos pos, BlockState state) {
        if (box.isInside(pos)) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private void set(int x, int y, int z, Block block) {
        set(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private void chest(BlockPos pos, ResourceKey<LootTable> table, boolean wet) {
        if (!box.isInside(pos)) return;
        set(pos, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, wet));
        RandomSource random = RandomSource.create(WorldPlan.hash(seed, pos.getX(), pos.getZ(), 90));
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, table);
    }

    private void crew(EntityType<? extends Mob> type, BlockPos pos) {
        if (!box.isInside(pos)) return;
        Mob mob = type.create(level.getLevel());
        if (mob == null) return;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
    }

    private boolean near(int x, int z, int margin) {
        return x >= box.minX() - margin && x <= box.maxX() + margin && z >= box.minZ() - margin && z <= box.maxZ() + margin;
    }

    // ---- islands

    /** Where the houses of a lived-in island stand: two to five of them, on dry ground. */
    static List<BlockPos> houses(long seed, WorldPlan.Island island) {
        List<BlockPos> found = new ArrayList<>();
        if (!island.inhabited()) return found;
        int wanted = 2 + (int) Math.floorMod(WorldPlan.hash(seed, island.x(), island.z(), 50), 4L);
        for (int k = 0; k < 24 && found.size() < wanted; k++) {
            double angle = island.angle() + k * 2.4, far = island.radius() * (0.15 + 0.02 * k);
            int x = island.x() + (int) (Math.cos(angle) * far), z = island.z() + (int) (Math.sin(angle) * far);
            if (WorldPlan.shore(seed, island, x, z) > 0.8) continue;
            if (found.stream().anyMatch(p -> Math.abs(p.getX() - x) < 9 && Math.abs(p.getZ() - z) < 9)) continue;
            found.add(new BlockPos(x, WorldPlan.top(seed, List.of(island), x, z), z));
        }
        return found;
    }

    /** One or two skulls left on an island where nobody lives. */
    static List<BlockPos> skulls(long seed, WorldPlan.Island island) {
        List<BlockPos> found = new ArrayList<>();
        if (island.inhabited()) return found;
        int wanted = 1 + (int) Math.floorMod(WorldPlan.hash(seed, island.x(), island.z(), 51), 2L);
        for (int k = 0; k < 24 && found.size() < wanted; k++) {
            double angle = island.angle() + 1 + k * 2.4, far = island.radius() * (0.3 + 0.025 * k);
            int x = island.x() + (int) (Math.cos(angle) * far), z = island.z() + (int) (Math.sin(angle) * far);
            if (WorldPlan.shore(seed, island, x, z) > 0.9) continue;
            found.add(new BlockPos(x, WorldPlan.top(seed, List.of(island), x, z) + 1, z));
        }
        return found;
    }

    void island(WorldPlan.Island island) {
        List<BlockPos> houses = houses(seed, island), skulls = skulls(seed, island);
        trees(island, houses, skulls);
        for (int i = 0; i < houses.size(); i++) {
            if (near(houses.get(i).getX(), houses.get(i).getZ(), 6)) house(island, houses.get(i), i);
        }
        for (BlockPos p : skulls) {
            set(p.below(), Blocks.COARSE_DIRT.defaultBlockState());
            int turn = (int) Math.floorMod(WorldPlan.hash(seed, p.getX(), p.getZ(), 52), 16L);
            set(p, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, turn));
        }
    }

    private void house(WorldPlan.Island island, BlockPos at, int number) {
        int wood = island.theme() == WorldPlan.FOREST ? 0 : island.theme() == WorldPlan.ROCKY ? 1
                : island.theme() == WorldPlan.JUNGLE ? 3 : island.theme() == WorldPlan.DESERT ? 2 : 0;
        int y = at.getY();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                // foundation down to the ground, then floor, walls and roof
                for (int f = y - 1; f > y - 8 && f > WorldPlan.top(seed, List.of(island), x, z) - 1; f--) set(x, f, z, Blocks.COBBLESTONE);
                set(x, y, z, PLANKS[wood]);
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2, corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                for (int up = 1; up <= 3; up++) {
                    boolean door = dx == 0 && dz == 2 && up <= 2;
                    boolean window = up == 2 && !corner && (dx == 0 || dz == 0);
                    Block block = corner ? LOGS[wood] : wall && !door ? window ? Blocks.GLASS_PANE : PLANKS[wood] : Blocks.AIR;
                    set(x, y + up, z, block);
                }
                set(x, y + 4, z, PLANKS[(wood + 1) % PLANKS.length]);
            }
        }
        set(at.getX() + 1, y + 1, at.getZ() - 1, Blocks.CRAFTING_TABLE);
        // only every other house has a chest
        if (number % 2 == 0) chest(at.offset(-1, 1, -1), loot("island_house"), false);
    }

    private void trees(WorldPlan.Island island, List<BlockPos> houses, List<BlockPos> skulls) {
        double often = switch (island.theme()) {
            case WorldPlan.JUNGLE -> 0.75;
            case WorldPlan.FOREST -> 0.55;
            case WorldPlan.TROPICAL -> 0.22;
            case WorldPlan.ROCKY -> 0.12;
            default -> 0.15;
        };
        for (int gx = Math.floorDiv(box.minX() - 4, TREE_GRID); gx <= Math.floorDiv(box.maxX() + 4, TREE_GRID); gx++) {
            for (int gz = Math.floorDiv(box.minZ() - 4, TREE_GRID); gz <= Math.floorDiv(box.maxZ() + 4, TREE_GRID); gz++) {
                if (WorldPlan.chance(seed, gx, gz, 60) > often) continue;
                int x = gx * TREE_GRID + (int) (WorldPlan.chance(seed, gx, gz, 61) * TREE_GRID);
                int z = gz * TREE_GRID + (int) (WorldPlan.chance(seed, gx, gz, 62) * TREE_GRID);
                if (WorldPlan.shore(seed, island, x, z) > 0.9) continue;
                if (houses.stream().anyMatch(p -> Math.abs(p.getX() - x) < 6 && Math.abs(p.getZ() - z) < 6)) continue;
                if (skulls.stream().anyMatch(p -> Math.abs(p.getX() - x) < 3 && Math.abs(p.getZ() - z) < 3)) continue;
                int y = WorldPlan.top(seed, List.of(island), x, z) + 1;
                tree(island.theme(), new BlockPos(x, y, z), WorldPlan.chance(seed, gx, gz, 63));
            }
        }
    }

    private void tree(int theme, BlockPos at, double luck) {
        switch (theme) {
            case WorldPlan.TROPICAL -> palm(at, 5 + (int) (luck * 4));
            case WorldPlan.FOREST -> {
                int kind = luck < 0.6 ? 0 : 2;
                round(at, LOGS[kind], kind == 0 ? Blocks.OAK_LEAVES : Blocks.BIRCH_LEAVES, 4 + (int) (luck * 3));
            }
            case WorldPlan.JUNGLE -> round(at, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, 3 + (int) (luck * 7));
            case WorldPlan.ROCKY -> round(at, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, 4 + (int) (luck * 3));
            default -> {
                if (luck < 0.5) set(at, Blocks.DEAD_BUSH.defaultBlockState());
                else for (int i = 0; i < 1 + (int) (luck * 3); i++) set(at.above(i), Blocks.CACTUS.defaultBlockState());
            }
        }
    }

    private void leaf(BlockPos pos, Block leaves) {
        if (box.isInside(pos) && level.getBlockState(pos).isAir()) {
            set(pos, leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
    }

    private void round(BlockPos at, Block log, Block leaves, int height) {
        for (int i = 0; i < height; i++) set(at.above(i), log.defaultBlockState());
        for (int dy = -2; dy <= 1; dy++) {
            int wide = dy < 0 ? 2 : 1;
            for (int dx = -wide; dx <= wide; dx++) {
                for (int dz = -wide; dz <= wide; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= wide + 1) leaf(at.offset(dx, height + dy, dz), leaves);
                }
            }
        }
    }

    private void palm(BlockPos at, int height) {
        for (int i = 0; i < height; i++) set(at.above(i), Blocks.JUNGLE_LOG.defaultBlockState());
        BlockPos crown = at.above(height);
        leaf(crown, Blocks.JUNGLE_LEAVES);
        for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int i = 1; i <= 3; i++) leaf(crown.offset(way[0] * i, i == 3 ? -1 : 0, way[1] * i), Blocks.JUNGLE_LEAVES);
        }
    }

    // ---- ships and wrecks

    /** Position of a point of the ship: along from the middle towards the bow, across to one side. */
    private static BlockPos part(WorldPlan.Ship ship, int base, int along, int across, int up) {
        return ship.alongX() ? new BlockPos(ship.x() + along, base + up, ship.z() + across)
                : new BlockPos(ship.x() + across, base + up, ship.z() + along);
    }

    /** A wreck lists to one side and loses planks; a sound ship does neither. */
    private void hull(WorldPlan.Ship ship, int base, int along, int across, int up, BlockState state) {
        if (ship.wreck()) {
            up += Math.round(along * 0.12F) + Math.round(across * 0.3F);
            if (WorldPlan.chance(seed, ship.x() + along * 31L, ship.z() + across * 31L + up, 70) < 0.22) return;
            if (state.hasProperty(BlockStateProperties.WATERLOGGED)) state = state.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        set(part(ship, base, along, across, up), state);
    }

    void ship(WorldPlan.Ship ship) {
        if (!near(ship.x(), ship.z(), 22)) return;
        int length = ship.length(), half = ship.half(), end = length / 2;
        // a sound ship has its deck just above the water; a wreck rests on the bottom
        int base = ship.wreck() ? WorldPlan.floor(seed, ship.x(), ship.z()) : 61;
        int wood = ship.wood();
        BlockState plank = PLANKS[wood].defaultBlockState(), log = LOGS[wood].defaultBlockState();
        BlockState fence = FENCES[wood].defaultBlockState();
        BlockState inside = (ship.wreck() ? Blocks.WATER : Blocks.AIR).defaultBlockState();
        for (int a = -end; a <= end; a++) {
            int bow = Math.max(0, a - (end - half - 1));
            int wide = Math.max(0, half - bow);
            for (int c = -wide; c <= wide; c++) {
                boolean side = Math.abs(c) == wide || a == -end;
                hull(ship, base, a, c, 0, Math.abs(c) < wide || wide == 0 ? plank : inside);
                hull(ship, base, a, c, 1, side ? plank : inside);
                hull(ship, base, a, c, 2, plank);
                if (side) hull(ship, base, a, c, 3, fence);
                else if (!ship.wreck()) set(part(ship, base, a, c, 3), Blocks.AIR.defaultBlockState());
            }
        }
        for (int m = 0; m < ship.masts(); m++) {
            int a = ship.masts() == 1 ? 1 : -end / 3 + m * (2 * end / 3) / (ship.masts() - 1) + 1;
            int tall = ship.wreck() ? 4 + m : 11;
            for (int up = 3; up < 3 + tall; up++) hull(ship, base, a, 0, up, log);
            if (ship.wreck()) continue;
            for (int up = 7; up <= 11; up++) {
                for (int c = -half; c <= half; c++) {
                    // the canvas hangs just ahead of the mast
                    hull(ship, base, a + 1, c, up, Blocks.WHITE_WOOL.defaultBlockState());
                }
            }
        }
        if (ship.wreck()) {
            BlockPos first = part(ship, base, -end / 2, 0, 1 + Math.round(-end / 2 * 0.12F));
            BlockPos second = part(ship, base, 0, 0, 1);
            chest(first, BuiltInLootTables.SHIPWRECK_SUPPLY, true);
            chest(second, BuiltInLootTables.SHIPWRECK_TREASURE, true);
            return;
        }
        // cabin at the stern with a door facing the bow
        int back = -end + 1, front = back + 3;
        for (int a = back; a <= front; a++) {
            for (int c = -half + 1; c <= half - 1; c++) {
                boolean wall = a == back || a == front || Math.abs(c) == half - 1;
                for (int up = 3; up <= 5; up++) {
                    boolean door = a == front && c == 0 && up <= 4;
                    if (wall && !door) set(part(ship, base, a, c, up), plank);
                }
                set(part(ship, base, a, c, 6), plank);
            }
        }
        chest(part(ship, base, back + 1, 0, 3), loot("ship_cargo"), false);
        int hands = 2 + (int) Math.floorMod(WorldPlan.hash(seed, ship.x(), ship.z(), 71), 2L);
        for (int i = 0; i < hands; i++) {
            crew(ship.pillagers() ? EntityType.PILLAGER : EntityType.VILLAGER,
                    part(ship, base, front + 2 + i, i % 2 * 2 - 1, 3));
        }
    }
}
