package com.niz.raftsurvival;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** Coral and kelp near spawn, then open ocean, then the dark abyss. */
public class RaftBiomes extends BiomeSource {
    public static final MapCodec<RaftBiomes> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Biome.CODEC.fieldOf("reef").forGetter(s -> s.reef),
            Biome.CODEC.fieldOf("kelp").forGetter(s -> s.kelp),
            Biome.CODEC.fieldOf("open").forGetter(s -> s.open),
            Biome.CODEC.fieldOf("abyss").forGetter(s -> s.abyss)
    ).apply(instance, RaftBiomes::new));

    private final Holder<Biome> reef, kelp, open, abyss;

    public RaftBiomes(Holder<Biome> reef, Holder<Biome> kelp, Holder<Biome> open, Holder<Biome> abyss) {
        this.reef = reef;
        this.kelp = kelp;
        this.open = open;
        this.abyss = abyss;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() { return Stream.of(reef, kelp, open, abyss); }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        // biome positions are in quarters of a block
        double bx = x * 4, bz = z * 4, far = Math.hypot(bx, bz);
        double patch = WorldPlan.noise(0, bx / 90, bz / 90, 80);
        if (far + patch * 200 > 1700) return abyss;
        if (far + patch * 200 > 800) return open;
        return patch > 0.5 ? reef : kelp;
    }
}
