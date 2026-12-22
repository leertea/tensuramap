package com.tensuraworld.map;

/** Small self-contained 2D value noise (no dependency on Minecraft internals). Output range is about [-1, 1]. */
public final class Noise {
    private Noise() {}

    private static int hash(int x, int z, int seed) {
        int h = seed * 0x27d4eb2d + x * 0x165667b1 + z * 0x85ebca6b;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        h *= 0x297a2d39;
        h ^= h >>> 15;
        return h;
    }

    private static double rand(int x, int z, int seed) {
        return (hash(x, z, seed) >>> 8) / (double) (1 << 24) * 2.0 - 1.0;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Single octave of value noise. */
    public static double value(double x, double z, int seed) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double u = fade(x - x0);
        double v = fade(z - z0);
        double a = rand(x0, z0, seed);
        double b = rand(x0 + 1, z0, seed);
        double c = rand(x0, z0 + 1, seed);
        double d = rand(x0 + 1, z0 + 1, seed);
        return lerp(lerp(a, b, u), lerp(c, d, u), v);
    }

    /** Fractal noise, roughly in [-1, 1]. */
    public static double fbm(double x, double z, int octaves, int seed) {
        double sum = 0.0;
        double amp = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * value(x, z, seed + i * 31);
            norm += amp;
            amp *= 0.5;
            // double the frequency and rotate a bit so the lattice does not show
            double rx = (x * 0.8 - z * 0.6) * 2.0 + 17.3;
            double rz = (x * 0.6 + z * 0.8) * 2.0 - 9.1;
            x = rx;
            z = rz;
        }
        return sum / norm;
    }

    /** Ridged noise (sharp crests), roughly in [-1, 1]. */
    public static double ridged(double x, double z, int octaves, int seed) {
        double sum = 0.0;
        double amp = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            double r = 1.0 - 2.0 * Math.abs(value(x, z, seed + i * 37));
            sum += amp * r;
            norm += amp;
            amp *= 0.5;
            double rx = (x * 0.8 - z * 0.6) * 2.0 + 5.7;
            double rz = (x * 0.6 + z * 0.8) * 2.0 + 23.9;
            x = rx;
            z = rz;
        }
        return sum / norm;
    }
}
