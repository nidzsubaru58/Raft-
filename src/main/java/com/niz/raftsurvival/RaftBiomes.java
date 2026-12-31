package com.niz.raftsurvival;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

/**
 * Coral and kelp near spawn, then open ocean, then the dark abyss. The dry land of an island has a land biome
 * to match its theme, so that structures made for land (from any mod) can generate there.
 */
public class RaftBiomes extends BiomeSource {
    public static final MapCodec<RaftBiomes> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Biome.CODEC.fieldOf("reef").forGetter(s -> s.reef),
            Biome.CODEC.fieldOf("kelp").forGetter(s -> s.kelp),
            Biome.CODEC.fieldOf("open").forGetter(s -> s.open),
            Biome.CODEC.fieldOf("abyss").forGetter(s -> s.abyss),
            // looked up by name, so worlds saved before islands had biomes still load
            RegistryOps.retrieveElement(Biomes.PLAINS),
            RegistryOps.retrieveElement(Biomes.FOREST),
            RegistryOps.retrieveElement(Biomes.JUNGLE),
            RegistryOps.retrieveElement(Biomes.TAIGA),
            RegistryOps.retrieveElement(Biomes.DESERT)
    ).apply(instance, RaftBiomes::new));

    private final Holder<Biome> reef, kelp, open, abyss;

    /** One for each island theme, in the order of WorldPlan's theme numbers. */
    private final List<Holder<Biome>> land;
    private volatile long seed;

    public RaftBiomes(Holder<Biome> reef, Holder<Biome> kelp, Holder<Biome> open, Holder<Biome> abyss,
                      Holder<Biome> tropical, Holder<Biome> forest, Holder<Biome> jungle, Holder<Biome> rocky,
                      Holder<Biome> desert) {
        this.land = List.of(tropical, forest, jungle, rocky, desert);
        this.reef = reef;
        this.kelp = kelp;
        this.open = open;
        this.abyss = abyss;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(Stream.of(reef, kelp, open, abyss), land.stream());
    }

    /** The generator passes the world seed on before any chunk is made: it decides where the islands are. */
    void setSeed(long levelSeed) { seed = levelSeed; }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        // biome positions are in quarters of a block
        double bx = x * 4, bz = z * 4, far = Math.hypot(bx, bz);
        for (WorldPlan.Island island : WorldPlan.islandsNear(seed, x * 4, z * 4, 0)) {
            if (WorldPlan.shore(seed, island, x * 4 + 2, z * 4 + 2) < 1) return land.get(island.theme());
        }
        double patch = WorldPlan.noise(0, bx / 90, bz / 90, 80);
        if (far + patch * 200 > 1700) return abyss;
        if (far + patch * 200 > 800) return open;
        return patch > 0.5 ? reef : kelp;
    }
}
