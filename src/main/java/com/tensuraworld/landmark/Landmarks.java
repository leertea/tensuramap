package com.tensuraworld.landmark;

import com.tensuraworld.map.Terrain;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The list of important places (tensura_world_landmarks.txt, made by tools/gen_landmarks.py).
 * Each line: "type x z seed". The terrain around a landmark is levelled (plateau) or raised (mound),
 * the buildings themselves are made by {@link Builders} while the chunks are decorated.
 */
public final class Landmarks {
    private Landmarks() {}

    public static final class Site {
        public final String type;
        public final int x;
        public final int z;
        public final long seed;
        private volatile int ground = Integer.MIN_VALUE;

        Site(String type, int x, int z, long seed) {
            this.type = type;
            this.x = x;
            this.z = z;
            this.seed = seed;
        }

        /** y of the top solid block in the middle of the site (before any levelling). */
        public int groundY() {
            int g = ground;
            if (g == Integer.MIN_VALUE) {
                synchronized (this) {
                    if (ground == Integer.MIN_VALUE) {
                        ground = (int) Math.floor(Terrain.rawHeight(x, z));
                    }
                    g = ground;
                }
            }
            return g;
        }
    }

    private static final Site[] SITES = load();

    public static Site[] sites() {
        return SITES;
    }

    private static Site[] load() {
        List<Site> list = new ArrayList<>();
        try (InputStream in = Landmarks.class.getResourceAsStream("/tensura_world_landmarks.txt")) {
            if (in != null) {
                BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    String[] p = line.split("\\s+");
                    if (p.length >= 4) {
                        list.add(new Site(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Long.parseLong(p[3])));
                    }
                }
            }
        } catch (IOException | NumberFormatException e) {
            // a broken landmark file must never crash the world: just build no landmarks
            list.clear();
        }
        return list.toArray(new Site[0]);
    }

    /** Radius of the completely flat area (blocks). 0 = no plateau. */
    static int flatRadius(String type) {
        switch (type) {
            case "dwarf_village":
                return 42;
            case "elf_village":
                return 40;
            case "castle_west":
            case "castle_east":
            case "castle_dwarf":
                return 56;
            case "labyrinth_gate":
                return 36;
            default:
                return 0;
        }
    }

    /** Radius where the plateau has faded back into the natural terrain. */
    static int blendRadius(String type) {
        return flatRadius(type) + 36;
    }

    /** Height of the mound (only Veldora's cave sits in a hill). */
    static double moundHeight(String type) {
        return "veldora".equals(type) ? 42.0 : 0.0;
    }

    private static final double MOUND_SIGMA = 40.0;

    /** Sites without trees: elves, towns and the gate stand in a meadow. */
    static boolean wantsClearing(String type) {
        switch (type) {
            case "elf_village":
            case "castle_west":
            case "castle_east":
            case "castle_dwarf":
            case "labyrinth_gate":
                return true;
            default:
                return false;
        }
    }

    private static double smooth(double t) {
        if (t <= 0.0) {
            return 0.0;
        }
        if (t >= 1.0) {
            return 1.0;
        }
        return t * t * (3.0 - 2.0 * t);
    }

    /** Applies the plateaus and mounds of nearby landmarks to the natural terrain height h. */
    public static double adjust(int x, int z, double h) {
        for (Site st : SITES) {
            int dx = x - st.x;
            int dz = z - st.z;
            long d2 = (long) dx * dx + (long) dz * dz;
            double mound = moundHeight(st.type);
            if (mound > 0.0) {
                if (d2 < 150L * 150L) {
                    double g = Math.exp(-d2 / (2.0 * MOUND_SIGMA * MOUND_SIGMA));
                    h += mound * g;
                }
                continue;
            }
            int flat = flatRadius(st.type);
            if (flat == 0) {
                continue;
            }
            int blend = blendRadius(st.type);
            if (d2 >= (long) blend * blend) {
                continue;
            }
            double d = Math.sqrt((double) d2);
            double w = 1.0 - smooth((d - flat) / (blend - flat));
            double target = st.groundY() + 0.5;
            h += (target - h) * w;
        }
        return h;
    }

    /** True where a site wants a tree-free meadow (used by the biome source). */
    public static boolean clearing(int x, int z) {
        for (Site st : SITES) {
            if (!wantsClearing(st.type)) {
                continue;
            }
            int r = flatRadius(st.type) + 6;
            int dx = x - st.x;
            int dz = z - st.z;
            if ((long) dx * dx + (long) dz * dz < (long) r * r) {
                return true;
            }
        }
        return false;
    }
}
