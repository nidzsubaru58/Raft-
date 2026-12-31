package com.niz.raftsurvival;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** The Raft World: an ocean that deepens away from spawn, with islands, ships and wrecks. */
public class RaftGenerator extends ChunkGenerator {
    public static final MapCodec<RaftGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
    ).apply(instance, RaftGenerator::new));
    private static final int MIN_Y = -64, SEA = 63;

    private long seed;

    public RaftGenerator(BiomeSource biomes) {
        super(biomes);
    }

    long seed() { return seed; }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    /**
     * Vanilla structures built for a shallow sea: they sit at a fixed height and would hang in mid water here.
     * Every other structure set, from any mod, is allowed wherever its biomes are in this ocean.
     */
    private static final java.util.Set<String> FLOATS = java.util.Set.of("minecraft:ocean_monuments", "minecraft:mineshafts");

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState random, long levelSeed) {
        seed = levelSeed;
        if (biomeSource instanceof RaftBiomes biomes) biomes.setSeed(levelSeed);
        return ChunkGeneratorStructureState.createForFlat(random, levelSeed, biomeSource,
                sets.listElements().filter(h -> !FLOATS.contains(h.key().location().toString())).map(h -> h));
    }

    /** The block at a height in a column whose highest ground is top. */
    private BlockState at(int y, int top, int floor, List<WorldPlan.Island> islands, int theme) {
        if (y == MIN_Y) return Blocks.BEDROCK.defaultBlockState();
        if (y > top) return (y < SEA ? Blocks.WATER : Blocks.AIR).defaultBlockState();
        if (y <= top - 4) return (y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
        boolean sea = top == floor;
        if (sea) return (top > 0 ? Blocks.SAND : Blocks.GRAVEL).defaultBlockState();
        // beaches and the slopes under the water
        if (top <= 64) return (y == top - 3 ? Blocks.SANDSTONE : Blocks.SAND).defaultBlockState();
        if (theme == WorldPlan.DESERT) return (y < top - 1 ? Blocks.SANDSTONE : Blocks.SAND).defaultBlockState();
        if (theme == WorldPlan.ROCKY && top > 68) return (y == top && (top & 3) == 0 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState();
        return (y == top ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures,
                                                       ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        List<WorldPlan.Island> islands = WorldPlan.islandsNear(seed, pos.getMiddleBlockX(), pos.getMiddleBlockZ(), 8);
        int theme = islands.isEmpty() ? 0 : islands.get(0).theme();
        Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = pos.getMinBlockX() + dx, z = pos.getMinBlockZ() + dz;
                int floor = WorldPlan.floor(seed, x, z), top = WorldPlan.top(seed, islands, x, z);
                for (int y = MIN_Y; y <= Math.max(top, SEA - 1); y++) {
                    BlockState state = at(y, top, floor, islands, theme);
                    chunk.setBlockState(p.set(x, y, z), state, false);
                    ocean.update(dx, y, dz, state);
                    surface.update(dx, y, dz, state);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        ChunkPos pos = chunk.getPos();
        BoundingBox box = new BoundingBox(pos.getMinBlockX(), MIN_Y, pos.getMinBlockZ(),
                pos.getMaxBlockX(), 200, pos.getMaxBlockZ());
        WorldBuild build = new WorldBuild(level, box, level.getSeed());
        int x = pos.getMiddleBlockX(), z = pos.getMiddleBlockZ();
        if (!WorldPlan.islandsNear(level.getSeed(), x, z, 40).isEmpty()) quench(level, pos);
        for (WorldPlan.Island island : WorldPlan.islandsNear(level.getSeed(), x, z, 16)) build.island(island);
        for (boolean wreck : new boolean[] {false, true}) {
            int cell = wreck ? WorldPlan.WRECK_CELL : WorldPlan.SHIP_CELL;
            var ship = WorldPlan.ship(level.getSeed(), Math.floorDiv(x, cell), Math.floorDiv(z, cell), wreck);
            if (ship != null) build.ship(ship);
        }
    }

    /** The sea biomes scatter lava lakes and springs, which would set island houses alight. */
    private static void quench(WorldGenLevel level, ChunkPos pos) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // this chunk's features can spill into its neighbours, so sweep those too
        for (int x = pos.getMinBlockX() - 16; x <= pos.getMaxBlockX() + 16; x++) {
            for (int z = pos.getMinBlockZ() - 16; z <= pos.getMaxBlockZ() + 16; z++) {
                for (int y = SEA - 8; y < 110; y++) {
                    if (level.getFluidState(p.set(x, y, z)).is(net.minecraft.tags.FluidTags.LAVA)) {
                        level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos pos = region.getCenter();
        var biome = region.getBiome(pos.getWorldPosition().atY(region.getMaxBuildHeight() - 1));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), pos.getMinBlockX(), pos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, biome, pos, random);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long levelSeed, RandomState random, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {}

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {}

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        int top = WorldPlan.top(seed, WorldPlan.islandsNear(seed, x, z, 0), x, z);
        boolean bed = type == Heightmap.Types.OCEAN_FLOOR || type == Heightmap.Types.OCEAN_FLOOR_WG;
        return (bed ? top : Math.max(top, SEA - 1)) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        List<WorldPlan.Island> islands = WorldPlan.islandsNear(seed, x, z, 0);
        int floor = WorldPlan.floor(seed, x, z), top = WorldPlan.top(seed, islands, x, z);
        int theme = islands.isEmpty() ? 0 : islands.get(0).theme();
        BlockState[] column = new BlockState[Math.max(top, SEA - 1) - MIN_Y + 1];
        for (int i = 0; i < column.length; i++) column[i] = at(MIN_Y + i, top, floor, islands, theme);
        return new NoiseColumn(MIN_Y, column);
    }

    @Override
    public int getSeaLevel() { return SEA; }

    @Override
    public int getMinY() { return MIN_Y; }

    @Override
    public int getGenDepth() { return 384; }

    @Override
    public int getSpawnHeight(LevelHeightAccessor level) { return SEA; }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Raft ocean, depth " + WorldPlan.depth(seed, pos.getX(), pos.getZ()));
    }
}
