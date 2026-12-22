package com.tensuraworld;

import com.mojang.serialization.MapCodec;
import com.tensuraworld.map.Terrain;
import com.tensuraworld.worldgen.TensuraBiomeSource;
import com.tensuraworld.worldgen.TensuraChunkGenerator;
import com.tensuraworld.worldgen.TensuraDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Tensura World: adds the world type "Tensura World" (a 50k x 50k block map of the Tensura continent).
 *
 * Java registers three building blocks:
 *  - tensura_world:tensura   (chunk generator: vanilla noise generator with the map terrain)
 *  - tensura_world:tensura   (biome source: picks biomes from the map)
 *  - tensura_world:map_blend (density function)
 * The world preset and the biome tags are plain data files.
 */
@Mod(TensuraWorldMod.MOD_ID)
public class TensuraWorldMod {
    public static final String MOD_ID = "tensura_world";

    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, MOD_ID);
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, MOD_ID);
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, MOD_ID);

    static {
        BIOME_SOURCES.register("tensura", () -> TensuraBiomeSource.CODEC);
        CHUNK_GENERATORS.register("tensura", () -> TensuraChunkGenerator.CODEC);
        DENSITY_TYPES.register("map_blend", () -> TensuraDensity.MAP_CODEC);
    }

    public TensuraWorldMod(IEventBus modEventBus) {
        BIOME_SOURCES.register(modEventBus);
        CHUNK_GENERATORS.register(modEventBus);
        DENSITY_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(TensuraWorldMod::onCreateSpawn);
    }

    /** New worlds start in the middle of the Jura forest (block 0,0) instead of wherever the vanilla climate says. */
    private static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level
                && level.dimension() == Level.OVERWORLD
                && level.getChunkSource().getGenerator() instanceof TensuraChunkGenerator) {
            int y = (int) Math.ceil(Terrain.height(0, 0)) + 2;
            event.getSettings().setSpawn(new BlockPos(0, y, 0), 0.0F);
            event.setCanceled(true);
        }
    }
}
