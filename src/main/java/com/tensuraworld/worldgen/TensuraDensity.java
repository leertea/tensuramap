package com.tensuraworld.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tensuraworld.map.MapData;
import com.tensuraworld.map.Terrain;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Replaces the vanilla overworld density by the Tensura continent:
 *  - inside the map and the 20,000 block ocean ring around it the terrain is built from {@link Terrain}
 *  - behind the ring the normal vanilla terrain takes over (with an 800 block transition)
 *
 * The data generator (tools/gen_noise_settings.py) wraps the vanilla "final_density"
 * and "initial_density_without_jaggedness" of the overworld noise settings with this function.
 */
public final class TensuraDensity implements DensityFunction {
    public static final MapCodec<TensuraDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("vanilla").forGetter(f -> f.vanilla),
            Codec.BOOL.fieldOf("initial").forGetter(f -> f.initial)
    ).apply(i, TensuraDensity::new));

    private static final KeyDispatchDataCodec<TensuraDensity> DATA_CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    /** Density change per block of height. 0.04 means a 25 block deep column goes from 0 to 1. */
    private static final double SLOPE = 0.04;
    /** Vanilla's "preliminary surface" threshold (initial_density_without_jaggedness > this = solid). */
    private static final double INITIAL_THRESHOLD = 0.390625;

    private final DensityFunction vanilla;
    private final boolean initial;

    public TensuraDensity(DensityFunction vanilla, boolean initial) {
        this.vanilla = vanilla;
        this.initial = initial;
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX();
        int y = context.blockY();
        int z = context.blockZ();

        double d = MapData.get().outsideDistance(x, z);
        double end = MapData.OCEAN_RING + MapData.BLEND;
        if (d >= end) {
            return vanilla.compute(context);
        }

        double h = Terrain.height(x, z);
        double own = (initial ? INITIAL_THRESHOLD : 0.0) + (h - y) * SLOPE;
        if (d <= MapData.OCEAN_RING) {
            return own;
        }

        double t = (d - MapData.OCEAN_RING) / MapData.BLEND;
        t = t * t * (3.0 - 2.0 * t);
        return own + (vanilla.compute(context) - own) * t;
    }

    @Override
    public void fillArray(double[] array, ContextProvider contextProvider) {
        contextProvider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new TensuraDensity(vanilla.mapAll(visitor), initial));
    }

    @Override
    public double minValue() {
        return -1_000_000.0;
    }

    @Override
    public double maxValue() {
        return 1_000_000.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return DATA_CODEC;
    }
}
