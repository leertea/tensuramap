package com.tensuraworld.map;

import java.util.Arrays;

/** Height of the Tensura continent at any block column. Pure function of (x, z); results are cached per thread. */
public final class Terrain {
    private Terrain() {}

    /** Height of the beach line. The sea level is 63, so blocks at 63.6 and higher stay dry. */
    public static final double SHORE = 63.6;
    private static final int SEED = 1337;

    private static final class Cache {
        final long[] keys = new long[8192];
        final double[] values = new double[8192];

        Cache() {
            Arrays.fill(keys, Long.MIN_VALUE);
        }
    }

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private static double smooth(double t) {
        if (t <= 0.0) {
            return 0.0;
        }
        if (t >= 1.0) {
            return 1.0;
        }
        return t * t * (3.0 - 2.0 * t);
    }

    /** Surface height (the first air block is at ceil of this value). */
    public static double height(int x, int z) {
        Cache c = CACHE.get();
        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        int idx = (int) ((key * 0x9E3779B97F4A7C15L) >>> 51);
        if (c.keys[idx] == key) {
            return c.values[idx];
        }
        double v = compute(x, z);
        c.keys[idx] = key;
        c.values[idx] = v;
        return v;
    }

    /** Signed distance to the coast in blocks (positive on land, negative at sea), with a little coast noise. */
    public static double coastDistance(double x, double z) {
        MapData m = MapData.get();
        return m.sdfBlocks(m.px(x), m.py(z)) + 70.0 * Noise.fbm(x / 600.0, z / 600.0, 3, SEED + 1);
    }

    /** Region id at a block column (never 0 on land). Borders are wobbled by noise so they do not look pixelated. */
    public static int region(double x, double z) {
        MapData m = MapData.get();
        double wx = x + 160.0 * Noise.fbm(x / 1100.0, z / 1100.0, 3, SEED + 7);
        double wz = z + 160.0 * Noise.fbm(x / 1100.0 + 31.7, z / 1100.0 - 12.3, 3, SEED + 8);
        int r = m.regionAt(m.px(wx), m.py(wz));
        if (r == 0) {
            r = m.regionAt(m.px(x), m.py(z));
        }
        if (r == 0) {
            r = m.nearestLandRegion(m.px(x), m.py(z));
        }
        return r == 0 ? Regions.JURA : r;
    }

    /** 0..1: how much of a river runs through this column. */
    public static double riverStrength(double x, double z) {
        MapData m = MapData.get();
        double sd = coastDistance(x, z);
        double base = m.baseAt(m.px(x), m.py(z));
        return riverStrength(x, z, sd, base);
    }

    private static double riverStrength(double x, double z, double sd, double base) {
        if (sd < 20.0 || base > 55.0) {
            return 0.0;
        }
        double rv = Math.abs(Noise.fbm(x / 2200.0, z / 2200.0, 2, SEED + 6));
        double bed = 1.0 - smooth((rv - 0.006) / 0.02);
        if (bed <= 0.0) {
            return 0.0;
        }
        double fade = smooth((sd - 20.0) / 200.0) * (1.0 - smooth((base - 25.0) / 30.0));
        return bed * fade;
    }

    private static double compute(double x, double z) {
        MapData m = MapData.get();
        double px = m.px(x);
        double py = m.py(z);
        double sd = m.sdfBlocks(px, py) + 70.0 * Noise.fbm(x / 600.0, z / 600.0, 3, SEED + 1);

        if (sd < 0.0) {
            double s = -sd;
            return SHORE
                    - 7.0 * smooth(s / 70.0)
                    - 26.0 * smooth(s / 1600.0)
                    + 2.5 * Noise.fbm(x / 200.0, z / 200.0, 3, SEED + 5) * smooth(s / 300.0);
        }

        double base = m.baseAt(px, py);
        double amp = m.ampAt(px, py);
        double ridgeMix = m.ridgeAt(px, py);
        double t = smooth(sd / 700.0);
        double beach = smooth(sd / 90.0);

        double big = Noise.fbm(x / 900.0, z / 900.0, 4, SEED + 2);
        double rid = Noise.ridged(x / 650.0, z / 650.0, 4, SEED + 3);
        double n = big * (1.0 - ridgeMix) + rid * ridgeMix;
        double detail = Noise.fbm(x / 70.0, z / 70.0, 3, SEED + 4) * 2.5 * (0.3 + 0.7 * t);

        double h = SHORE + 1.6 * beach + t * (base + amp * (n * 0.5 + 0.35)) + detail;

        double river = riverStrength(x, z, sd, base);
        if (river > 0.0 && h > 61.0) {
            h -= (h - 61.0) * river;
        }
        return h;
    }
}
