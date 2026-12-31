package com.niz.raftsurvival;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.core.Direction;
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

    /** Where the houses of a lived-in island stand: one to three of them, on the beach. */
    static List<BlockPos> houses(long seed, WorldPlan.Island island) {
        if (!island.inhabited()) return new ArrayList<>();
        int wanted = 1 + (int) Math.floorMod(WorldPlan.hash(seed, island.x(), island.z(), 50), 3L);
        return beach(seed, island, wanted);
    }

    /** Every other island where nobody lives has one fallen house. */
    static List<BlockPos> ruins(long seed, WorldPlan.Island island) {
        if (island.inhabited() || island.variant() % 2 != 0) return new ArrayList<>();
        return beach(seed, island, 1);
    }

    /** Spots just inside the coast, well apart; y is the floor of a house on stilts. */
    private static List<BlockPos> beach(long seed, WorldPlan.Island island, int wanted) {
        List<BlockPos> found = new ArrayList<>();
        for (int k = 0; k < 24 && found.size() < wanted; k++) {
            double angle = island.angle() + 0.5 + k * 2.4;
            for (double far = island.radius() * 1.3; far > island.radius() * 0.2; far -= 2) {
                int x = island.x() + (int) (Math.cos(angle) * far), z = island.z() + (int) (Math.sin(angle) * far);
                if (WorldPlan.shore(seed, island, x, z) > 0.88) continue;
                if (found.stream().noneMatch(p -> Math.abs(p.getX() - x) < 26 && Math.abs(p.getZ() - z) < 26)) {
                    int y = Math.max(66, WorldPlan.top(seed, List.of(island), x, z) + 3);
                    found.add(new BlockPos(x, y, z));
                }
                break;
            }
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
        List<BlockPos> houses = houses(seed, island), ruins = ruins(seed, island), skulls = skulls(seed, island);
        List<BlockPos> built = new ArrayList<>(houses);
        built.addAll(ruins);
        trees(island, built, skulls);
        for (int i = 0; i < houses.size(); i++) {
            if (near(houses.get(i).getX(), houses.get(i).getZ(), 26)) house(island, houses.get(i), i, false);
        }
        for (BlockPos p : ruins) {
            if (near(p.getX(), p.getZ(), 26)) house(island, p, 1, true);
        }
        for (BlockPos p : skulls) {
            set(p.below(), Blocks.COARSE_DIRT.defaultBlockState());
            int turn = (int) Math.floorMod(WorldPlan.hash(seed, p.getX(), p.getZ(), 52), 16L);
            set(p, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, turn));
        }
    }

    // ---- building helpers

    /** A block whose shape depends on its neighbours gets them worked out when the chunk is finished. */
    private void put(BlockPos pos, BlockState state) {
        if (!box.isInside(pos)) return;
        set(pos, state);
        Block block = state.getBlock();
        if (block instanceof CrossCollisionBlock || block instanceof StairBlock) {
            level.getChunk(pos).markPosForPostprocessing(pos);
        }
    }

    private static BlockState stairs(Block block, Direction high) {
        return block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, high);
    }

    private static BlockState lantern(boolean hanging) {
        return Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, hanging);
    }

    /** Local coordinates: u to the right, w towards the front, from a middle point. */
    private record Frame(BlockPos origin, Direction front) {
        BlockPos at(int u, int up, int w) {
            return origin.relative(front, w).relative(front.getClockWise(), u).above(up);
        }
    }

    // ---- houses

    private void house(WorldPlan.Island island, BlockPos at, int number, boolean ruin) {
        int dx = at.getX() - island.x(), dz = at.getZ() - island.z();
        Direction front = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        Frame f = new Frame(at, front);
        Direction back = front.getOpposite();
        int wood = island.theme() == WorldPlan.ROCKY ? 1 : island.theme() == WorldPlan.JUNGLE ? 3 : 0;
        Block stair = wood == 1 ? Blocks.SPRUCE_STAIRS : wood == 3 ? Blocks.JUNGLE_STAIRS : Blocks.OAK_STAIRS;
        BlockState plank = PLANKS[wood].defaultBlockState(), log = LOGS[wood].defaultBlockState();
        BlockState fence = FENCES[wood].defaultBlockState(), air = Blocks.AIR.defaultBlockState();

        // floor and porch on stilts, everything above cleared
        for (int u = -5; u <= 5; u++) {
            for (int w = -4; w <= 6; w++) {
                for (int up = 1; up <= 10; up++) set(f.at(u, up, w), air);
                if (ruin && w > -4 && Math.abs(u - 1) <= 1 && rot(f.at(u, 0, w), 80) < 0.7) continue;
                if (Math.abs(u) <= 4 && w >= -3) put(f.at(u, 0, w), plank);
            }
        }
        for (int u : new int[] {-4, 0, 4}) {
            for (int w : new int[] {-3, 0, 3, 6}) stilt(island, f.at(u, ruin && u == 0 ? -2 : -1, w), LOGS[wood]);
        }

        // walls with corner posts, windows and a door
        for (int u = -4; u <= 4; u++) {
            for (int w = -3; w <= 3; w++) {
                if (Math.abs(u) != 4 && Math.abs(w) != 3) continue;
                boolean post = (Math.abs(u) == 4 || u == 0) && Math.abs(w) == 3;
                for (int up = 1; up <= 4; up++) {
                    boolean door = w == 3 && u == -1 && up <= 2;
                    boolean window = (up == 2 || up == 3) && !post && (Math.abs(u) == 2 || (Math.abs(u) == 4 && w == 0));
                    if (ruin && !post && rot(f.at(u, up, w), 81) < 0.12 + 0.1 * up) continue;
                    if (ruin && Math.abs(u - 1) <= 1 && up > 1) continue;
                    BlockState state = post ? log : door ? air
                            : window ? ruin ? air : Blocks.GLASS_PANE.defaultBlockState() : plank;
                    put(f.at(u, up, w), state);
                }
            }
        }

        // the roof: two thatched slopes with timber edges, gables at the ends
        for (int k = 0; k <= 4; k++) {
            int up = 4 + k;
            for (int u = -5; u <= 5; u++) {
                for (int side : new int[] {1, -1}) {
                    int w = side * (4 - k);
                    BlockPos pos = f.at(u, up, w);
                    boolean edge = Math.abs(u) == 5 || k == 0;
                    if (ruin && Math.abs(u - 1) <= 1) continue;
                    if (ruin && rot(pos, 82) < 0.3) {
                        if (Math.floorMod(u, 3) == 0) put(pos, fence);
                        continue;
                    }
                    double r = rot(pos, 83);
                    BlockState state = w == 0 ? plank
                            : edge || r < 0.35 ? stairs(stair, side > 0 ? back : front)
                            : r < 0.9 ? Blocks.HAY_BLOCK.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
                    put(pos, state);
                }
            }
            for (int w = -(3 - k); w <= 3 - k; w++) {
                for (int u : new int[] {-4, 4}) {
                    if (ruin && rot(f.at(u, up, w), 84) < 0.4) continue;
                    put(f.at(u, up, w), w == 0 && k == 1 && !ruin ? Blocks.GLASS_PANE.defaultBlockState() : plank);
                }
            }
        }

        // porch: rail, posts, its own low roof and steps down to the sand
        for (int u = -4; u <= 4; u++) {
            for (int w = 4; w <= 6; w++) {
                boolean rim = w == 6 || Math.abs(u) == 4;
                if (rim && !(w == 6 && u >= -2 && u <= 0) && !(ruin && rot(f.at(u, 1, w), 85) < 0.6)) put(f.at(u, 1, w), fence);
            }
            if (!ruin) put(f.at(u, 4, 5), stairs(stair, back));
        }
        if (!ruin) {
            for (int u : new int[] {-4, 4}) {
                put(f.at(u, 2, 6), fence);
                put(f.at(u, 3, 6), fence);
                put(f.at(u, 4, 6), Blocks.SPRUCE_SLAB.defaultBlockState());
                put(f.at(u, 3, 5), lantern(true));
                put(f.at(u, 4, 4), plank);
            }
        }
        for (int step = 1; step <= 4; step++) {
            for (int u = -2; u <= 0; u++) {
                BlockPos pos = f.at(u, -step + 1, 6 + step);
                if (pos.getY() <= WorldPlan.top(seed, List.of(island), pos.getX(), pos.getZ())) continue;
                if (ruin && rot(pos, 86) < 0.4) continue;
                for (int up = 1; up <= 3; up++) set(pos.above(up), air);
                put(pos, stairs(stair, back));
            }
        }

        // leaves creeping over the walls
        for (int u = -5; u <= 5; u++) {
            BlockPos eave = f.at(u, 3, 4);
            if (rot(eave, 87) > (ruin ? 0.45 : 0.15) || Math.abs(u) > 4) continue;
            for (int i = 0; i < 1 + (int) (rot(eave, 88) * 3); i++) {
                if (box.isInside(eave.below(i))) set(eave.below(i), Blocks.VINE.defaultBlockState()
                        .setValue(VineBlock.getPropertyForFace(back), true));
            }
        }

        if (ruin) {
            // fallen beams and boards on the floor and the sand
            for (int i = 0; i < 6; i++) put(f.at(1, i / 2 - 2, 7 - i), log.setValue(BlockStateProperties.AXIS, front.getAxis()));
            for (int i = 0; i < 24; i++) {
                int u = (int) (rot(at.offset(i, 0, 0), 89) * 15) - 7, w = (int) (rot(at.offset(0, 0, i), 89) * 8) + 5;
                BlockPos pos = f.at(u, 0, w);
                int y = WorldPlan.top(seed, List.of(island), pos.getX(), pos.getZ()) + 1;
                if (y > 63) put(new BlockPos(pos.getX(), y, pos.getZ()), i % 3 == 0
                        ? Blocks.SPRUCE_TRAPDOOR.defaultBlockState() : Blocks.OAK_SLAB.defaultBlockState());
            }
            shore(island, f);
            return;
        }
        shore(island, f);

        // chimney with smoke
        for (int up = 1; up <= 10; up++) set(f.at(2, up, -2).getX(), at.getY() + up, f.at(2, up, -2).getZ(), Blocks.COBBLESTONE);
        put(f.at(2, 11, -2), Blocks.CAMPFIRE.defaultBlockState());

        // inside and on the porch
        put(f.at(3, 1, -2), Blocks.CRAFTING_TABLE.defaultBlockState());
        put(f.at(1, 1, -2), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front));
        put(f.at(3, 1, 4), Blocks.BARREL.defaultBlockState());
        put(f.at(3, 1, 5), Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front));
        put(f.at(-3, 1, 4), Blocks.POTTED_FERN.defaultBlockState());
        put(f.at(0, 4, 0), plank);
        put(f.at(0, 3, 0), lantern(true));
        // only every other house has a chest
        if (number % 2 == 0) chest(f.at(-3, 1, -2), loot("island_house"), false);
        if (number == 0) dock(island, f, wood);
    }

    /** Palms, rocks and washed-up barrels around a house. */
    private void shore(WorldPlan.Island island, Frame f) {
        int[][] palms = {{-9, -2}, {-8, -7}, {9, -3}, {7, -8}, {-10, 6}};
        for (int i = 0; i < palms.length; i++) {
            BlockPos p = f.at(palms[i][0], 0, palms[i][1]);
            int y = WorldPlan.top(seed, List.of(island), p.getX(), p.getZ()) + 1;
            if (y > 63) palm(new BlockPos(p.getX(), y, p.getZ()), 6 + i % 4);
        }
        int[][] rocks = {{-7, 3}, {-8, 4}, {-7, 4}, {8, 1}, {8, 2}, {9, 2}, {7, 7}};
        for (int i = 0; i < rocks.length; i++) {
            BlockPos p = f.at(rocks[i][0], 0, rocks[i][1]);
            int y = WorldPlan.top(seed, List.of(island), p.getX(), p.getZ()) + 1;
            set(p.getX(), y, p.getZ(), i % 2 == 0 ? Blocks.ANDESITE : Blocks.COBBLESTONE);
            if (i % 3 == 0) set(p.getX(), y + 1, p.getZ(), Blocks.STONE);
        }
        BlockPos p = f.at(-5, 0, 8);
        set(p.getX(), WorldPlan.top(seed, List.of(island), p.getX(), p.getZ()) + 1, p.getZ(), Blocks.BARREL);
    }

    private double rot(BlockPos pos, int salt) {
        return WorldPlan.chance(seed, pos.getX() + pos.getY() * 7919L, pos.getZ(), salt);
    }

    private void stilt(WorldPlan.Island island, BlockPos from, Block log) {
        int ground = WorldPlan.top(seed, List.of(island), from.getX(), from.getZ());
        for (int y = from.getY(); y > ground && y > from.getY() - 16; y--) set(from.getX(), y, from.getZ(), log);
    }

    /** A boardwalk out over the water, ending in a little hut and a raft with a sail. */
    private void dock(WorldPlan.Island island, Frame f, int wood) {
        int y = 63 - f.origin().getY();
        BlockState plank = PLANKS[wood].defaultBlockState(), fence = FENCES[wood].defaultBlockState();
        for (int w = 9; w <= 18; w++) {
            for (int u = 5; u <= 6; u++) {
                BlockPos pos = f.at(u, y, w);
                if (WorldPlan.top(seed, List.of(island), pos.getX(), pos.getZ()) < 63) put(pos, plank);
            }
            if (w % 4 == 2) {
                stilt(island, f.at(4, y, w), LOGS[wood]);
                put(f.at(4, y + 1, w), fence);
            }
        }
        for (int u = 2; u <= 9; u++) {
            for (int w = 19; w <= 24; w++) {
                put(f.at(u, y, w), plank);
                boolean wall = u >= 4 && u <= 8 && w >= 20 && w <= 23 && (u == 4 || u == 8 || w == 20 || w == 23);
                for (int up = 1; up <= 3 && wall; up++) {
                    if (!(w == 20 && u == 6 && up < 3)) put(f.at(u, y + up, w), plank);
                }
            }
        }
        for (int u : new int[] {2, 9}) {
            for (int w : new int[] {19, 24}) {
                stilt(island, f.at(u, y - 1, w), LOGS[wood]);
                put(f.at(u, y + 1, w), LOGS[wood].defaultBlockState());
                put(f.at(u, y + 2, w), lantern(false));
            }
        }
        for (int u = 3; u <= 9; u++) {
            put(f.at(u, y + 4, 19), stairs(Blocks.SPRUCE_STAIRS, f.front()));
            put(f.at(u, y + 4, 24), stairs(Blocks.SPRUCE_STAIRS, f.front().getOpposite()));
            for (int w = 20; w <= 23; w++) put(f.at(u, y + 4, w), Blocks.SPRUCE_PLANKS.defaultBlockState());
            for (int w = 21; w <= 22; w++) put(f.at(u, y + 5, w), Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        // the raft
        for (int u = 12; u <= 15; u++) {
            for (int w = 19; w <= 23; w++) put(f.at(u, y - 1, w), LOGS[wood].defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, f.front().getAxis()));
        }
        for (int up = 0; up <= 4; up++) put(f.at(13, y + up, 21), fence);
        for (int u = 12; u <= 15; u++) {
            for (int up = 2; up <= 4; up++) put(f.at(u, y + up, 22), Blocks.WHITE_WOOL.defaultBlockState());
        }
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

    /** A trunk that leans as it rises, under long drooping fronds. */
    private void palm(BlockPos at, int height) {
        Direction lean = Direction.from2DDataValue((int) Math.floorMod(WorldPlan.hash(seed, at.getX(), at.getZ(), 64), 4L));
        BlockPos top = at;
        for (int i = 0; i < height + 2; i++) {
            top = at.above(i).relative(lean, i * i * 3 / ((height + 2) * (height + 2)));
            set(top, Blocks.JUNGLE_LOG.defaultBlockState());
        }
        BlockPos crown = top.above();
        leaf(crown, Blocks.JUNGLE_LEAVES);
        leaf(crown.above(), Blocks.JUNGLE_LEAVES);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                boolean straight = dx == 0 || dz == 0;
                for (int i = 1; i <= (straight ? 4 : 3); i++) {
                    leaf(crown.offset(dx * i, i == 1 ? 0 : i == 2 ? 0 : -(i - 2), dz * i), Blocks.JUNGLE_LEAVES);
                }
                if (straight) leaf(crown.offset(dx * 4, -3, dz * 4), Blocks.JUNGLE_LEAVES);
            }
        }
    }

    // ---- ships and wrecks

    /** Half the width of the hull this far from the middle, at full height. */
    private static double beam(WorldPlan.Ship ship, int along) {
        double t = along / (double) (ship.length() / 2);
        if (t > 0.35) return Math.max(0, ship.half() * (1 - Math.pow((t - 0.35) / 0.65, 2)));
        if (t < -0.7) return ship.half() - (-0.7 - t) * 4;
        return ship.half();
    }

    /**
     * One block of a ship. A wreck is broken in two, the halves settling at their own angles,
     * with planks rotted away.
     */
    private void hull(WorldPlan.Ship ship, Frame f, int across, int up, int along, BlockState state) {
        if (ship.wreck()) {
            if (Math.abs(along) <= 1) return;
            int shift = along > 0 ? Math.round(along * 0.22F + across * 0.15F)
                    : Math.round(-along * 0.06F + across * 0.4F) - 1;
            BlockPos pos = f.at(across, up + shift, along);
            double lost = Math.abs(along) <= 3 ? 0.5 : state.is(Blocks.WHITE_WOOL) ? 0.45 : 0.1;
            if (rot(pos, 70) < lost) return;
            if (rot(pos, 72) < 0.08 && state.is(net.minecraft.tags.BlockTags.PLANKS)) {
                state = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            }
            if (state.hasProperty(BlockStateProperties.WATERLOGGED)) state = state.setValue(BlockStateProperties.WATERLOGGED, true);
            put(pos, state);
            return;
        }
        put(f.at(across, up, along), state);
    }

    void ship(WorldPlan.Ship ship) {
        if (!near(ship.x(), ship.z(), 36)) return;
        int half = ship.half(), end = ship.length() / 2;
        // a sound ship has its main deck just above the water; a wreck rests on the bottom
        int base = ship.wreck() ? WorldPlan.floor(seed, ship.x(), ship.z()) : 59;
        Frame f = new Frame(new BlockPos(ship.x(), base, ship.z()), ship.alongX() ? Direction.EAST : Direction.SOUTH);
        Direction bow = f.front(), stern = bow.getOpposite(), right = bow.getClockWise(), left = right.getOpposite();
        int wood = ship.wood() == 2 ? 0 : ship.wood();   // birch looks bare as a hull
        BlockState plank = PLANKS[wood].defaultBlockState(), log = LOGS[wood].defaultBlockState();
        BlockState fence = FENCES[wood].defaultBlockState(), dark = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState inside = (ship.wreck() ? Blocks.WATER : Blocks.AIR).defaultBlockState();
        BlockState sail = Blocks.WHITE_WOOL.defaultBlockState(), stripe = Blocks.BLUE_WOOL.defaultBlockState();

        // the rounded hull and main deck
        double[] fill = {0.3, 0.6, 0.82, 0.95, 1.0};
        for (int a = -end; a <= end; a++) {
            double beam = beam(ship, a);
            int rise = Math.max(0, (int) Math.round((a / (double) end - 0.7) * 10));
            for (int up = Math.min(rise, 4); up <= 4; up++) {
                int wide = (int) Math.round(beam * fill[up]);
                for (int c = -wide; c <= wide; c++) {
                    boolean skin = Math.abs(c) == wide || up == 0 || up == rise || a == -end;
                    BlockState state = up == 4 ? plank : skin ? up <= 1 ? dark : up == 3 ? log.setValue(
                            BlockStateProperties.AXIS, bow.getAxis()) : plank : inside;
                    if (up == 2 && Math.abs(c) == wide && wide > 1 && Math.floorMod(a, 4) == 0) {
                        state = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, c > 0 ? right : left);
                    }
                    hull(ship, f, c, up, a, state);
                }
            }
            int wide = (int) Math.round(beam);
            for (int c = -wide; c <= wide; c++) {
                if (!ship.wreck()) {
                    for (int up = 5; up <= 8; up++) put(f.at(c, up, a), inside);
                }
                if (Math.abs(c) == wide || Math.abs(c) > (int) Math.round(beam(ship, a + 1))) hull(ship, f, c, 5, a, fence);
            }
        }

        // the stern castle: a cabin with windows, an upper deck and steps up to it
        int front = -end + Math.max(7, ship.length() / 4);
        for (int a = -end; a <= front; a++) {
            int wide = (int) Math.round(beam(ship, a));
            for (int c = -wide; c <= wide; c++) {
                boolean wall = a == -end || a == front || Math.abs(c) == wide;
                for (int up = 5; up <= 7 && wall; up++) {
                    boolean door = a == front && c == 0 && up <= 6;
                    boolean window = up == 6 && Math.floorMod(a + c, 2) == 0 && a != front;
                    hull(ship, f, c, up, a, door ? inside : window ? Blocks.GLASS_PANE.defaultBlockState()
                            : up == 7 ? dark : plank);
                }
                hull(ship, f, c, 8, a, plank);
                if (wall) hull(ship, f, c, 9, a, fence);
            }
        }
        int sternWide = (int) Math.round(beam(ship, -end));
        for (int i = 0; i < 4; i++) {
            hull(ship, f, half - 1, 5 + i, front + 4 - i, stairs(Blocks.SPRUCE_STAIRS, stern));
        }
        for (int c : new int[] {-sternWide, sternWide}) {
            hull(ship, f, c, 10, -end, ship.wreck() ? fence : lantern(false));
        }
        // the wheel stand
        hull(ship, f, 0, 9, -end + 3, fence);
        hull(ship, f, 0, 10, -end + 3, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()
                .setValue(BlockStateProperties.OPEN, true).setValue(BlockStateProperties.HORIZONTAL_FACING, bow));

        // bowsprit, golden figurehead and an anchor over the side
        for (int i = 0; i <= 8; i++) hull(ship, f, 0, 5 + i / 2, end - 1 + i, log.setValue(BlockStateProperties.AXIS, bow.getAxis()));
        hull(ship, f, 0, 4, end + 1, Blocks.GOLD_BLOCK.defaultBlockState());
        hull(ship, f, 0, 3, end + 1, stairs(Blocks.DARK_OAK_STAIRS, stern));
        int anchorAt = end / 2, side = (int) Math.round(beam(ship, anchorAt)) + 1;
        hull(ship, f, side, 4, anchorAt, Blocks.CHAIN.defaultBlockState());
        hull(ship, f, side, 3, anchorAt, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        for (int a = -1; a <= 1; a++) hull(ship, f, side, 2, anchorAt + a, Blocks.POLISHED_BLACKSTONE.defaultBlockState());

        // masts, yards, striped sails and flags
        int masts = ship.masts();
        for (int m = 0; m < masts; m++) {
            int a = masts == 2 ? (m == 0 ? -end / 3 : end / 3) : (m - 1) * end / 2;
            boolean main = masts == 3 ? m == 1 : m == 1;
            int tall = (main ? 24 : 20) - (ship.length() < 37 ? 4 : 0);
            if (ship.wreck()) tall = 9 + m * 2;
            for (int up = 5; up <= tall; up++) hull(ship, f, 0, up, a, log);
            // the sails hang in two or three tiers, each a little smaller and bellied forward
            int from = 10, width = half + 2;
            for (int tier = 0; tier < 3 && from + 3 < tall; tier++) {
                int high = tier == 0 ? Math.min(6, tall - from - 1) : Math.min(4, tall - from - 1);
                int yard = from + high;
                for (int c = -width - 1; c <= width + 1; c++) {
                    hull(ship, f, c, yard, a + 1, log.setValue(BlockStateProperties.AXIS, right.getAxis()));
                }
                for (int up = from; up < yard; up++) {
                    // narrower at the head and foot, so the canvas looks filled with wind
                    int cloth = up == from || up == yard - 1 ? width - 1 : width;
                    for (int c = -cloth; c <= cloth; c++) {
                        boolean belly = Math.abs(c) < width - 1 && up > from && up < yard - 1;
                        hull(ship, f, c, up, a + (belly ? 2 : 1), Math.abs(c) <= 0 ? stripe : sail);
                    }
                }
                from = yard + 2;
                width -= 2;
                if (width < 2) break;
            }
            if (!ship.wreck()) {
                for (int i = 1; i <= 3; i++) put(f.at(0, tall + 1, a - i), i == 2 ? Blocks.WHITE_WOOL.defaultBlockState() : stripe);
                put(f.at(0, tall + 1, a), fence);
            }
        }

        // the triangular sail out on the bowsprit
        int foremost = masts == 2 ? end / 3 : end / 2;
        for (int a = foremost + 3; a <= end + 6; a++) {
            int head = 6 + (end + 6 - a) * 9 / Math.max(1, end + 3 - foremost);
            for (int up = 6 + Math.max(0, a - end) / 2; up <= Math.min(head, 16); up++) hull(ship, f, 0, up, a, sail);
        }

        if (ship.wreck()) {
            // a mast that came down across the deck, and boards strewn over the sea bed
            for (int i = 0; i < 16; i++) put(f.at(i - 7, 12 - i / 2, 4 + i / 3), log.setValue(BlockStateProperties.AXIS, right.getAxis()));
            for (int i = 0; i < 60; i++) {
                int u = (int) (rot(f.origin().offset(i, 0, 0), 73) * (half * 2 + 14)) - half - 7;
                int w = (int) (rot(f.origin().offset(0, 0, i), 73) * (ship.length() + 8)) - end - 4;
                BlockPos pos = f.at(u, 0, w);
                BlockPos bed = new BlockPos(pos.getX(), WorldPlan.floor(seed, pos.getX(), pos.getZ()) + 1, pos.getZ());
                if (Math.abs(u) <= half && Math.abs(w) <= end) continue;
                put(bed, (i % 7 == 0 ? Blocks.BARREL : i % 3 == 0 ? Blocks.OAK_PLANKS : Blocks.OAK_SLAB).defaultBlockState());
            }
            chest(f.at(0, 1 + Math.round(end * 0.06F * 0.5F), -end / 2), BuiltInLootTables.SHIPWRECK_SUPPLY, true);
            chest(f.at(0, 1 + Math.round(end * 0.22F * 0.4F), end * 2 / 5), BuiltInLootTables.SHIPWRECK_TREASURE, true);
            return;
        }
        chest(f.at(0, 5, -end + 2), loot("ship_cargo"), false);
        put(f.at(2, 5, -end + 2), Blocks.CRAFTING_TABLE.defaultBlockState());
        put(f.at(0, 7, -end + 3), lantern(true));
        for (int c : new int[] {-half + 2, half - 2}) {
            put(f.at(c, 5, 3), Blocks.BARREL.defaultBlockState());
            put(f.at(c, 6, front), Blocks.AIR.defaultBlockState());
        }
        int hands = 2 + (int) Math.floorMod(WorldPlan.hash(seed, ship.x(), ship.z(), 71), 2L);
        for (int i = 0; i < hands; i++) {
            crew(ship.pillagers() ? EntityType.PILLAGER : EntityType.VILLAGER, f.at(i % 2 * 4 - 2, 5, i));
        }
    }
}
