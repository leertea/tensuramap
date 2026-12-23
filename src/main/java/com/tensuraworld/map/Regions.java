package com.tensuraworld.map;

/** Region ids as painted in tools/region_map.png (see tools/build_map.py). The keys are also the names used in the world preset. */
public final class Regions {
    private Regions() {}

    public static final String[] KEYS = {
            "ocean", "jura", "dwargon", "ice", "empire", "falmuth", "ingrassia", "brumund", "western",
            "ruberion", "barren", "sarion", "ulgrasia", "frumbrosia", "yuuraazania", "shitav", "dragons", "eldorado"
    };

    public static final int JURA = 1;
    public static final int DWARGON = 2;
    public static final int ICE = 3;
    public static final int EMPIRE = 4;
    public static final int WESTERN = 8;
    public static final int BARREN = 10;
    public static final int DRAGONS = 16;

    /** Share of a region that is covered by the FIRST biome of its tag (the "main" biome, e.g. the Tensura Ancient Forest). */
    public static double primaryWeight(int region) {
        switch (region) {
            case JURA:
                return 0.88;
            case EMPIRE:
                return 0.35;   // lots of forest types in the east
            case WESTERN:
                return 0.58;   // plains with a few more vanilla forests
            default:
                return 0.62;
        }
    }

    /** Above this height the region uses its "<key>_peaks" biome tag (0 = never). */
    public static double peakHeight(int region) {
        if (region == DWARGON) {
            return 270.0;
        }
        if (region == ICE) {
            return 175.0;
        }
        return 0.0;
    }
}
