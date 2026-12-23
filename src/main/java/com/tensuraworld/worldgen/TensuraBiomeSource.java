package com.tensuraworld.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tensuraworld.landmark.Landmarks;
import com.tensuraworld.map.MapData;
import com.tensuraworld.map.Noise;
import com.tensuraworld.map.Regions;
import com.tensuraworld.map.Terrain;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

/**
 * Chooses the biome from the Tensura map.
 *
 * "outside" is the normal overworld biome source, used behind the 20,000 block ocean ring and for underground cave biomes.
 * "sets" maps a name (a kingdom, "beach", "river", an ocean type, ...) to a biome tag.
 * The FIRST biome of a tag is the main biome of that kingdom, the others are mixed in as patches.
 * Biomes that do not exist (mod not installed) are skipped silently because the tags list them as optional.
 */
public class TensuraBiomeSource extends BiomeSource {
    public static final MapCodec<TensuraBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("outside").forGetter(s -> s.outside),
            Codec.unboundedMap(Codec.STRING, RegistryCodecs.homogeneousList(Registries.BIOME)).fieldOf("sets").forGetter(s -> s.sets)
    ).apply(i, TensuraBiomeSource::new));

    private final BiomeSource outside;
    private final Map<String, HolderSet<Biome>> sets;

    public TensuraBiomeSource(BiomeSource outside, Map<String, HolderSet<Biome>> sets) {
        this.outside = outside;
        this.sets = sets;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        Stream<Holder<Biome>> all = outside.possibleBiomes().stream();
        for (HolderSet<Biome> set : sets.values()) {
            all = Stream.concat(all, set.stream());
        }
        return all;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        int x = (qx << 2) + 2;
        int z = (qz << 2) + 2;
        int y = qy << 2;

        MapData map = MapData.get();
        if (map.outsideDistance(x, z) >= MapData.OCEAN_RING) {
            return outside.getNoiseBiome(qx, qy, qz, sampler);
        }

        double h = Terrain.height(x, z);
        if (y < h - 28.0 && y < 48) {
            // deep underground: only the vanilla cave biomes. Everything else (e.g. frozen oceans) would
            // make surface features such as icebergs appear at the wrong places, because many features
            // look up the biome at the bottom of the world.
            Holder<Biome> cave = outside.getNoiseBiome(qx, qy, qz, sampler);
            if (cave.is(Biomes.LUSH_CAVES) || cave.is(Biomes.DRIPSTONE_CAVES) || cave.is(Biomes.DEEP_DARK)) {
                return cave;
            }
        }

        double sd = Terrain.coastDistance(x, z);
        String key;
        double primary = 0.62;

        if (sd < 0.0) {
            double nz = (z - map.minZ()) / (map.maxZ() - map.minZ());
            String band = nz < 0.22 ? "_cold" : (nz > 0.70 ? "_warm" : "");
            key = (h < 47.0 ? "ocean_deep" : "ocean_shallow") + band;
        } else {
            int region = Terrain.region(x, z);
            primary = Regions.primaryWeight(region);
            if (sd < 55.0 && region != Regions.DWARGON) {
                key = region == Regions.ICE ? "snowy_beach" : "beach";
            } else if (Landmarks.clearing(x, z)) {
                key = "clearing";
            } else if (h < 62.0 && Terrain.riverStrength(x, z) > 0.5) {
                key = region == Regions.ICE ? "frozen_river" : "river";
            } else {
                key = Regions.KEYS[region];
                double peak = Regions.peakHeight(region);
                if (peak > 0.0 && h > peak && sets.containsKey(key + "_peaks")) {
                    key = key + "_peaks";
                }
            }
        }

        HolderSet<Biome> set = sets.get(key);
        if (set == null || set.size() == 0) {
            return outside.getNoiseBiome(qx, qy, qz, sampler);
        }
        int n = set.size();
        if (n == 1) {
            return set.get(0);
        }

        double v = Noise.fbm(x / 420.0, z / 420.0, 2, 77 + key.hashCode());
        double r = Math.max(0.0, Math.min(1.0, 0.5 + 0.85 * v));
        if (r < primary) {
            return set.get(0);
        }
        int idx = 1 + (int) ((r - primary) / (1.0 - primary) * (n - 1));
        return set.get(Math.min(idx, n - 1));
    }
}
