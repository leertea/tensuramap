package com.tensuraworld.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;

/**
 * A normal noise chunk generator (caves, aquifers, ores, structures, surface rules all stay vanilla),
 * but the terrain shape comes from the Tensura map inside the map area.
 *
 * It reads the vanilla noise settings given in the world preset ("minecraft:overworld") and swaps two
 * density functions of its router for {@link TensuraDensity}-wrapped versions.
 */
public class TensuraChunkGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<TensuraChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(g -> g.originalSettings)
    ).apply(i, i.stable(TensuraChunkGenerator::new)));

    /** Build height of the Tensura world (y -64 .. 639). Must match data/tensura_world/dimension_type/tall_overworld.json. */
    public static final int TALL_HEIGHT = 704;

    private final Holder<NoiseGeneratorSettings> originalSettings;

    public TensuraChunkGenerator(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings) {
        super(biomeSource, Holder.direct(wrap(settings.value())));
        this.originalSettings = settings;
    }

    private static NoiseGeneratorSettings wrap(NoiseGeneratorSettings s) {
        NoiseRouter r = s.noiseRouter();
        DensityFunction initial = new TensuraDensity(r.initialDensityWithoutJaggedness(), true);
        DensityFunction fin = new TensuraDensity(r.finalDensity(), false);
        NoiseRouter router = new NoiseRouter(
                r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(),
                r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges(),
                initial, fin,
                r.veinToggle(), r.veinRidged(), r.veinGap());
        NoiseSettings old = s.noiseSettings();
        NoiseSettings tall = NoiseSettings.create(old.minY(), TALL_HEIGHT, old.noiseSizeHorizontal(), old.noiseSizeVertical());
        return new NoiseGeneratorSettings(
                tall, s.defaultBlock(), s.defaultFluid(), router, s.surfaceRule(), s.spawnTarget(),
                s.seaLevel(), s.disableMobGeneration(), s.isAquifersEnabled(), s.oreVeinsEnabled(), s.useLegacyRandomSource());
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        super.applyBiomeDecoration(level, chunk, structureManager);
        LandmarkDecorator.decorate(level, chunk.getPos());
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }
}
