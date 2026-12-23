package com.tensuraworld.worldgen;

import com.tensuraworld.landmark.Builders;
import com.tensuraworld.landmark.Landmarks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;

/** Builds the part of every landmark that lies inside the chunk that is being decorated. */
final class LandmarkDecorator {
    private LandmarkDecorator() {}

    static void decorate(WorldGenLevel level, ChunkPos chunk) {
        int minX = chunk.getMinBlockX();
        int maxX = chunk.getMaxBlockX();
        int minZ = chunk.getMinBlockZ();
        int maxZ = chunk.getMaxBlockZ();
        for (Landmarks.Site site : Landmarks.sites()) {
            int r = Builders.reach(site.type);
            if (site.x + r < minX || site.x - r > maxX || site.z + r < minZ || site.z - r > maxZ) {
                continue;
            }
            McSink sink = new McSink(level, minX, maxX, minZ, maxZ);
            Builders.build(sink, site.type, site.x, site.z, site.groundY(), site.seed);
        }
    }
}
