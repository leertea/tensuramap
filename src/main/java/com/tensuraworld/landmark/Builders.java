package com.tensuraworld.landmark;

import java.util.Random;

/**
 * Procedural landmark buildings. Every builder is a pure function of (type, centre, ground height, seed),
 * so each chunk can rebuild the whole thing and only write its own part (see {@link Sink#inside}).
 * "gy" is the y of the top solid ground block; floors are placed at gy, walls start at gy + 1.
 */
public final class Builders {
    private Builders() {}

    public static final int N = 0;
    public static final int E = 1;
    public static final int S = 2;
    public static final int W = 3;

    /** Material palette of a settlement. */
    public record Pal(Blk wall, Blk beam, Blk plank, Blk floor, Stair roof, Blk roofFill, Blk path) {}

    public static final Pal DWARF = new Pal(Blk.STONE_BRICKS, Blk.SPRUCE_LOG, Blk.SPRUCE_PLANKS, Blk.COBBLESTONE,
            Stair.COBBLESTONE, Blk.COBBLESTONE, Blk.GRAVEL);
    public static final Pal WEST = new Pal(Blk.STONE_BRICKS, Blk.OAK_LOG, Blk.BIRCH_PLANKS, Blk.STONE_BRICKS,
            Stair.BRICK, Blk.BRICKS, Blk.COBBLESTONE);
    public static final Pal EAST = new Pal(Blk.DEEPSLATE_BRICKS, Blk.DARK_OAK_LOG, Blk.DARK_OAK_PLANKS, Blk.POLISHED_DEEPSLATE,
            Stair.DEEPSLATE_BRICK, Blk.DEEPSLATE_BRICKS, Blk.DEEPSLATE_TILES);

    /** How far (in blocks) from its centre a landmark of this type can touch the world. */
    public static int reach(String type) {
        switch (type) {
            case "veldora":
                return 100;
            case "castle_west":
            case "castle_east":
            case "castle_dwarf":
                return 62;
            case "dwarf_village":
            case "elf_village":
                return 58;
            case "labyrinth_gate":
                return 40;
            default:
                return 0;
        }
    }

    public static void build(Sink s, String type, int cx, int cz, int gy, long seed) {
        Random r = new Random(seed);
        switch (type) {
            case "veldora":
                veldora(s, cx, cz, gy);
                break;
            case "dwarf_village":
                dwarfVillage(s, cx, cz, gy, r);
                break;
            case "elf_village":
                elfVillage(s, cx, cz, gy, r);
                break;
            case "castle_west":
                castle(s, cx, cz, gy, WEST, r);
                break;
            case "castle_east":
                castle(s, cx, cz, gy, EAST, r);
                break;
            case "castle_dwarf":
                castle(s, cx, cz, gy, DWARF, r);
                break;
            case "labyrinth_gate":
                labyrinthGate(s, cx, cz, gy, r);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------------------------------------

    private static void put(Sink s, int x, int y, int z, Blk b) {
        if (s.inside(x, z)) {
            s.set(x, y, z, b);
        }
    }

    private static void disc(Sink s, int cx, int cz, int r, int y, Blk b) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz <= r * r) {
                    put(s, cx + dx, y, cz + dz, b);
                }
            }
        }
    }

    /** Removes everything (trees, boulders) above the ground inside a circle. */
    private static void clear(Sink s, int cx, int cz, int r, int gy, int height) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r || !s.inside(cx + dx, cz + dz)) {
                    continue;
                }
                for (int y = gy + 1; y <= gy + height; y++) {
                    s.set(cx + dx, y, cz + dz, Blk.AIR);
                }
            }
        }
    }

    private static void ellipsoid(Sink s, int cx, int cy, int cz, int rx, int ry, int rz, Blk a, Blk b, Random rnd, int minY) {
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dz = -rz; dz <= rz; dz++) {
                if (!s.inside(cx + dx, cz + dz)) {
                    continue;
                }
                for (int dy = -ry; dy <= ry; dy++) {
                    if (cy + dy < minY) {
                        continue;
                    }
                    double v = (double) (dx * dx) / (rx * rx) + (double) (dy * dy) / (ry * ry) + (double) (dz * dz) / (rz * rz);
                    if (v <= 1.0) {
                        s.set(cx + dx, cy + dy, cz + dz, rnd.nextInt(4) == 0 ? b : a);
                    }
                }
            }
        }
    }

    private static void line(Sink s, int x0, int z0, int x1, int z1, int y, Blk b) {
        int dx = x1 - x0;
        int dz = z1 - z0;
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (steps == 0 ? 0 : Math.round((float) dx * i / steps));
            int z = z0 + (steps == 0 ? 0 : Math.round((float) dz * i / steps));
            put(s, x, y, z, b);
        }
    }

    private static void post(Sink s, int x, int gy, int z, int h, Blk b) {
        if (!s.inside(x, z)) {
            return;
        }
        for (int y = gy + 1; y <= gy + h; y++) {
            s.set(x, y, z, b);
        }
        s.set(x, gy + h + 1, z, Blk.LANTERN);
    }

    /** Side of a rectangle that faces the point (px, pz). */
    private static int sideTowards(int hx, int hz, int px, int pz) {
        int dx = px - hx;
        int dz = pz - hz;
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? E : W;
        }
        return dz > 0 ? S : N;
    }

    // ---------------------------------------------------------------------------------------------
    // houses
    // ---------------------------------------------------------------------------------------------

    /**
     * Gabled house. w and d must be odd (5 or 7). door = side with the door.
     * kind: 0 = home, 1 = forge, 2 = smithy, 3 = empty.
     */
    static void house(Sink s, int x0, int z0, int w, int d, int gy, Pal p, int door, int kind) {
        final int wh = 4;
        // floor
        s.fill(x0, gy, z0, x0 + w - 1, gy, z0 + d - 1, p.floor());
        // walls
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                if (!s.inside(x, z)) {
                    continue;
                }
                boolean ex = x == x0 || x == x0 + w - 1;
                boolean ez = z == z0 || z == z0 + d - 1;
                if (ex || ez) {
                    boolean corner = ex && ez;
                    for (int y = gy + 1; y <= gy + wh; y++) {
                        Blk b = corner ? p.beam() : (y == gy + 1 ? p.wall() : p.plank());
                        boolean window = y == gy + 2 && !corner
                                && ((ez && (x - x0) % 2 == 0) || (ex && (z - z0) % 2 == 0));
                        s.set(x, y, z, window ? Blk.GLASS : b);
                    }
                } else {
                    for (int y = gy + 1; y < gy + wh; y++) {
                        s.set(x, y, z, Blk.AIR);
                    }
                    s.set(x, gy + wh, z, p.plank());
                }
            }
        }
        // door
        int dxp;
        int dzp;
        switch (door) {
            case N:
                dxp = x0 + w / 2;
                dzp = z0;
                break;
            case E:
                dxp = x0 + w - 1;
                dzp = z0 + d / 2;
                break;
            case S:
                dxp = x0 + w / 2;
                dzp = z0 + d - 1;
                break;
            default:
                dxp = x0;
                dzp = z0 + d / 2;
                break;
        }
        put(s, dxp, gy + 1, dzp, Blk.AIR);
        put(s, dxp, gy + 2, dzp, Blk.AIR);
        // roof
        int layers = (w + 1) / 2;
        for (int k = 0; k < layers; k++) {
            int y = gy + wh + 1 + k;
            int xl = x0 - 1 + k;
            int xr = x0 + w - k;
            for (int z = z0 - 1; z <= z0 + d; z++) {
                if (s.inside(xl, z)) {
                    s.stairs(xl, y, z, p.roof(), E, false);
                }
                if (s.inside(xr, z)) {
                    s.stairs(xr, y, z, p.roof(), W, false);
                }
            }
            for (int x = xl + 1; x <= xr - 1; x++) {
                if (x >= x0 && x <= x0 + w - 1) {
                    put(s, x, y, z0, p.plank());
                    put(s, x, y, z0 + d - 1, p.plank());
                }
            }
        }
        int ridgeY = gy + wh + 1 + layers;
        int xc = x0 + (w - 1) / 2;
        for (int z = z0 - 1; z <= z0 + d; z++) {
            put(s, xc, ridgeY, z, p.roofFill());
        }
        interior(s, x0, z0, w, d, gy, door, kind);
    }

    private static void interior(Sink s, int x0, int z0, int w, int d, int gy, int door, int kind) {
        // lantern in a corner, items along the wall opposite to the door
        put(s, x0 + w - 2, gy + 1, z0 + d - 2, Blk.LANTERN);
        Blk[] items;
        switch (kind) {
            case 1:
                items = new Blk[] {Blk.FURNACE, Blk.BLAST_FURNACE, Blk.ANVIL};
                break;
            case 2:
                items = new Blk[] {Blk.SMITHING_TABLE, Blk.GRINDSTONE, Blk.BARREL};
                break;
            case 0:
                items = new Blk[] {Blk.CRAFTING_TABLE, Blk.BARREL};
                break;
            default:
                return;
        }
        for (int i = 0; i < items.length; i++) {
            int x;
            int z;
            switch (door) {
                case N:
                    x = x0 + 1 + i;
                    z = z0 + d - 2;
                    break;
                case S:
                    x = x0 + 1 + i;
                    z = z0 + 1;
                    break;
                case E:
                    x = x0 + 1;
                    z = z0 + 1 + i;
                    break;
                default:
                    x = x0 + w - 2;
                    z = z0 + 1 + i;
                    break;
            }
            if (x == x0 + w - 2 && z == z0 + d - 2) {
                continue;   // keep the lantern
            }
            put(s, x, gy + 1, z, items[i]);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // dwarf village
    // ---------------------------------------------------------------------------------------------

    private static void dwarfVillage(Sink s, int cx, int cz, int gy, Random r) {
        Pal p = DWARF;
        clear(s, cx, cz, 40, gy, 36);
        disc(s, cx, cz, 9, gy, Blk.COBBLESTONE);
        // houses on a ring
        int n = 6 + r.nextInt(3);
        double start = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = start + Math.PI * 2 * i / n + (r.nextDouble() - 0.5) * 0.25;
            int rad = 22 + r.nextInt(6);
            int hx = cx + (int) Math.round(Math.cos(a) * rad);
            int hz = cz + (int) Math.round(Math.sin(a) * rad);
            int w = r.nextBoolean() ? 5 : 7;
            int d = r.nextBoolean() ? 5 : 7;
            int door = sideTowards(hx, hz, cx, cz);
            int x0 = hx - w / 2;
            int z0 = hz - d / 2;
            line(s, hx, hz, cx, cz, gy, Blk.GRAVEL);
            line(s, hx + 1, hz, cx + 1, cz, gy, Blk.GRAVEL);
            house(s, x0, z0, w, d, gy, p, door, i == 0 ? 1 : (i == 1 ? 2 : (i % 2 == 0 ? 0 : 3)));
        }
        // central forge hall
        house(s, cx - 3, cz - 4, 7, 9, gy, p, S, 1);
        // lamp posts around the plaza
        post(s, cx - 10, gy, cz - 10, 3, p.beam());
        post(s, cx + 10, gy, cz - 10, 3, p.beam());
        post(s, cx - 10, gy, cz + 10, 3, p.beam());
        post(s, cx + 10, gy, cz + 10, 3, p.beam());
    }

    // ---------------------------------------------------------------------------------------------
    // elf village
    // ---------------------------------------------------------------------------------------------

    private static void elfVillage(Sink s, int cx, int cz, int gy, Random r) {
        clear(s, cx, cz, 38, gy, 62);
        // the great tree (canopy first, trunk afterwards)
        ellipsoid(s, cx, gy + 28, cz, 13, 9, 13, Blk.OAK_LEAVES, Blk.AZALEA_LEAVES, r, gy + 22);
        s.fill(cx - 1, gy + 1, cz - 1, cx + 1, gy + 30, cz + 1, Blk.OAK_LOG);
        disc(s, cx, cz, 7, gy + 20, Blk.SPRUCE_PLANKS);
        for (int y = gy + 1; y <= gy + 26; y++) {
            if (s.inside(cx, cz + 2)) {
                s.ladder(cx, y, cz + 2, S);
            }
        }
        for (int i = 0; i < 10; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            int rad = 4 + r.nextInt(8);
            int lx = cx + (int) Math.round(Math.cos(a) * rad);
            int lz = cz + (int) Math.round(Math.sin(a) * rad);
            if (s.inside(lx, lz)) {
                s.hangingLantern(lx, gy + 22 + r.nextInt(3), lz, false);
            }
        }
        for (int i = 0; i < 4; i++) {
            int lx = cx + (i % 2 == 0 ? 6 : -6);
            int lz = cz + (i < 2 ? 6 : -6);
            put(s, lx, gy + 21, lz, Blk.LANTERN);
        }
        // tree houses on a ring
        int n = 6;
        double start = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = start + Math.PI * 2 * i / n;
            int rad = 24 + r.nextInt(6);
            int hx = cx + (int) Math.round(Math.cos(a) * rad);
            int hz = cz + (int) Math.round(Math.sin(a) * rad);
            treeHouse(s, hx, hz, gy, 8 + r.nextInt(5), r);
            line(s, hx, hz, cx, cz, gy, Blk.COARSE_DIRT);
        }
    }

    private static void treeHouse(Sink s, int cx, int cz, int gy, int trunkH, Random r) {
        int top = gy + trunkH;
        // canopy over the hut first
        ellipsoid(s, cx - 1, top + 4, cz, 5, 3, 5, Blk.OAK_LEAVES, Blk.AZALEA_LEAVES, r, top + 5);
        // trunk 2x2 and platform
        s.fill(cx, gy + 1, cz, cx + 1, top, cz + 1, Blk.OAK_LOG);
        disc(s, cx - 1, cz, 5, top, Blk.SPRUCE_PLANKS);
        // hut 5x5 at x cx-3..cx+1, z cz-2..cz+2
        int x0 = cx - 3;
        int z0 = cz - 2;
        for (int x = x0; x <= x0 + 4; x++) {
            for (int z = z0; z <= z0 + 4; z++) {
                if (!s.inside(x, z)) {
                    continue;
                }
                boolean ex = x == x0 || x == x0 + 4;
                boolean ez = z == z0 || z == z0 + 4;
                for (int y = top + 1; y <= top + 3; y++) {
                    if (ex || ez) {
                        boolean corner = ex && ez;
                        boolean window = y == top + 2 && !corner && ((ez && x == x0 + 2) || (ex && z == z0 + 2));
                        s.set(x, y, z, window ? Blk.GLASS : (corner ? Blk.OAK_LOG : Blk.BIRCH_PLANKS));
                    } else if (!(x >= cx && x <= cx + 1 && z >= cz && z <= cz + 1)) {
                        s.set(x, y, z, Blk.AIR);
                    }
                }
                if (!(x >= cx && x <= cx + 1 && z >= cz && z <= cz + 1)) {
                    s.set(x, top + 4, z, Blk.BIRCH_PLANKS);
                } else {
                    s.set(x, top + 4, z, Blk.OAK_LOG);
                }
            }
        }
        // door on the west wall
        put(s, x0, top + 1, cz, Blk.AIR);
        put(s, x0, top + 2, cz, Blk.AIR);
        // ladder on the east side of the trunk
        for (int y = gy + 1; y <= top + 1; y++) {
            if (s.inside(cx + 2, cz)) {
                s.ladder(cx + 2, y, cz, E);
            }
        }
        put(s, cx + 2, top, cz, Blk.AIR);
        put(s, cx - 1, top + 1, cz + 1, Blk.LANTERN);
        put(s, x0 - 2, top + 1, cz - 2, Blk.LANTERN);
        put(s, x0 - 2, top + 1, cz + 2, Blk.LANTERN);
    }

    // ---------------------------------------------------------------------------------------------
    // walled town with keep (west / east / dwarf)
    // ---------------------------------------------------------------------------------------------

    private static void castle(Sink s, int cx, int cz, int gy, Pal p, Random r) {
        final int H = 34;
        clear(s, cx, cz, 52, gy, 40);
        // streets
        s.fill(cx - 2, gy, cz - H, cx + 2, gy, cz + H, p.path());
        s.fill(cx - H, gy, cz - 2, cx + H, gy, cz + 2, p.path());
        disc(s, cx, cz, 12, gy, p.path());
        // walls
        for (int x = cx - H; x <= cx + H; x++) {
            for (int z = cz - H; z <= cz + H; z++) {
                if (!s.inside(x, z)) {
                    continue;
                }
                int dist = Math.max(Math.abs(x - cx), Math.abs(z - cz));
                if (dist >= H - 2) {
                    for (int y = gy + 1; y <= gy + 7; y++) {
                        s.set(x, y, z, p.wall());
                    }
                    s.set(x, gy + 8, z, dist == H && (x + z) % 2 == 0 ? p.wall() : Blk.AIR);
                }
            }
        }
        // gate (south side)
        s.fill(cx - 3, gy + 1, cz + H - 2, cx + 3, gy + 6, cz + H, Blk.AIR);
        s.fill(cx - 4, gy + 1, cz + H - 2, cx - 4, gy + 7, cz + H, p.beam());
        s.fill(cx + 4, gy + 1, cz + H - 2, cx + 4, gy + 7, cz + H, p.beam());
        s.fill(cx - 3, gy + 7, cz + H - 2, cx + 3, gy + 7, cz + H, p.beam());
        put(s, cx - 3, gy + 1, cz + H + 1, Blk.LANTERN);
        put(s, cx + 3, gy + 1, cz + H + 1, Blk.LANTERN);
        // towers
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                tower(s, cx + sx * H, cz + sz * H, gy, p);
            }
        }
        // keep
        keep(s, cx, cz, gy, p);
        // houses in the four quarters
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int doorA = sz > 0 ? N : S;
                house(s, cx + sx * 20 - 3, cz + sz * 12 - 2, 7, 5, gy, p, doorA, (sx + sz + 2) % 4 == 0 ? 1 : 0);
                int doorB = sx > 0 ? W : E;
                house(s, cx + sx * 12 - 2, cz + sz * 24 - 3, 5, 7, gy, p, doorB, 3);
            }
        }
        // lamp posts along the main street
        for (int i = -28; i <= 28; i += 14) {
            if (i != 0) {
                post(s, cx + 3, gy, cz + i, 3, p.beam());
                post(s, cx - 3, gy, cz + i, 3, p.beam());
            }
        }
    }

    private static void tower(Sink s, int tx, int tz, int gy, Pal p) {
        for (int x = tx - 3; x <= tx + 3; x++) {
            for (int z = tz - 3; z <= tz + 3; z++) {
                if (!s.inside(x, z)) {
                    continue;
                }
                boolean edge = x == tx - 3 || x == tx + 3 || z == tz - 3 || z == tz + 3;
                for (int y = gy + 1; y <= gy + 12; y++) {
                    if (edge) {
                        boolean window = (y == gy + 8 || y == gy + 9) && (x == tx || z == tz);
                        s.set(x, y, z, window ? Blk.GLASS : p.wall());
                    } else {
                        s.set(x, y, z, Blk.AIR);
                    }
                }
                s.set(x, gy + 13, z, p.floor());
                if (edge && (x + z) % 2 == 0) {
                    s.set(x, gy + 14, z, p.wall());
                }
            }
        }
        put(s, tx, gy + 14, tz, Blk.LANTERN);
    }

    private static void keep(Sink s, int cx, int cz, int gy, Pal p) {
        for (int x = cx - 7; x <= cx + 7; x++) {
            for (int z = cz - 7; z <= cz + 7; z++) {
                if (!s.inside(x, z)) {
                    continue;
                }
                boolean ex = x == cx - 7 || x == cx + 7;
                boolean ez = z == cz - 7 || z == cz + 7;
                s.set(x, gy, z, p.floor());
                for (int y = gy + 1; y <= gy + 14; y++) {
                    if (ex || ez) {
                        boolean corner = ex && ez;
                        int off = ex ? z - cz : x - cx;
                        boolean window = !corner && (y == gy + 4 || y == gy + 5 || y == gy + 11 || y == gy + 12)
                                && (off == -3 || off == 3);
                        s.set(x, y, z, corner ? p.beam() : (window ? Blk.GLASS : p.wall()));
                    } else if (y == gy + 7) {
                        s.set(x, y, z, p.plank());
                    } else {
                        s.set(x, y, z, Blk.AIR);
                    }
                }
                s.set(x, gy + 15, z, p.roofFill());
                if ((ex || ez) && (x + z) % 2 == 0) {
                    s.set(x, gy + 16, z, p.wall());
                }
            }
        }
        // entrance on the south side
        s.fill(cx - 1, gy + 1, cz + 7, cx + 1, gy + 4, cz + 7, Blk.AIR);
        // opening in the upper floor and a ladder up
        put(s, cx - 6, gy + 7, cz - 5, Blk.AIR);
        for (int y = gy + 1; y <= gy + 7; y++) {
            if (s.inside(cx - 6, cz - 5)) {
                s.ladder(cx - 6, y, cz - 5, E);
            }
        }
        // light and furniture
        put(s, cx - 5, gy + 1, cz + 5, Blk.LANTERN);
        put(s, cx + 5, gy + 1, cz + 5, Blk.LANTERN);
        put(s, cx + 5, gy + 8, cz + 5, Blk.LANTERN);
        put(s, cx - 5, gy + 8, cz + 5, Blk.LANTERN);
        put(s, cx, gy + 1, cz - 5, Blk.CRAFTING_TABLE);
        put(s, cx + 1, gy + 1, cz - 5, Blk.BARREL);
        // flag pole
        for (int y = gy + 16; y <= gy + 22; y++) {
            put(s, cx, y, cz, p.beam());
        }
        put(s, cx, gy + 23, cz, Blk.LANTERN);
    }

    // ---------------------------------------------------------------------------------------------
    // Veldora's cave
    // ---------------------------------------------------------------------------------------------

    private static void veldora(Sink s, int cx, int cz, int gy) {
        // domed chamber carved into the mound
        final int rx = 21;
        final int ry = 12;
        for (int dx = -rx - 1; dx <= rx + 1; dx++) {
            for (int dz = -rx - 1; dz <= rx + 1; dz++) {
                if (!s.inside(cx + dx, cz + dz)) {
                    continue;
                }
                double rr = (double) (dx * dx + dz * dz) / (rx * rx);
                if (rr > 1.0) {
                    continue;
                }
                s.set(cx + dx, gy, cz + dz, Blk.DEEPSLATE_TILES);
                for (int y = gy + 1; y <= gy + ry + 1; y++) {
                    double v = rr + (double) ((y - gy - 1) * (y - gy - 1)) / (ry * ry);
                    if (v <= 1.0) {
                        s.set(cx + dx, y, cz + dz, Blk.AIR);
                    }
                }
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist >= 11 && dist < 12.5) {
                    s.set(cx + dx, gy, cz + dz, Blk.CRYING_OBSIDIAN);
                } else if (dist >= 7 && dist < 8.5) {
                    s.set(cx + dx, gy, cz + dz, Blk.OBSIDIAN);
                } else if (dist >= 15.5 && dist < 16.5) {
                    s.set(cx + dx, gy, cz + dz, Blk.POLISHED_DEEPSLATE);
                }
            }
        }
        // spokes of the seal
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8;
            for (int rr = 3; rr <= 15; rr++) {
                put(s, cx + (int) Math.round(Math.cos(a) * rr), gy, cz + (int) Math.round(Math.sin(a) * rr), Blk.CRYING_OBSIDIAN);
            }
        }
        // pillars
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8 + Math.PI / 8;
            int px = cx + (int) Math.round(Math.cos(a) * 15);
            int pz = cz + (int) Math.round(Math.sin(a) * 15);
            for (int y = gy + 1; y <= gy + 7; y++) {
                put(s, px, y, pz, y == gy + 7 ? Blk.CHISELED_STONE_BRICKS : Blk.POLISHED_DEEPSLATE);
            }
            put(s, px, gy + 8, pz, Blk.SOUL_LANTERN);
        }
        // the cage in the middle
        s.fill(cx - 2, gy + 1, cz - 2, cx + 2, gy + 1, cz + 2, Blk.OBSIDIAN);
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                boolean edge = x == cx - 2 || x == cx + 2 || z == cz - 2 || z == cz + 2;
                if (!s.inside(x, z)) {
                    continue;
                }
                for (int y = gy + 2; y <= gy + 7; y++) {
                    s.set(x, y, z, edge ? Blk.IRON_BARS : Blk.AIR);
                }
                s.set(x, gy + 8, z, Blk.OBSIDIAN);
            }
        }
        s.fill(cx - 1, gy + 2, cz - 1, cx + 1, gy + 6, cz + 1, Blk.PURPLE_GLASS);
        put(s, cx, gy + 4, cz, Blk.AMETHYST);
        // entrance tunnel to the south
        for (int z = cz + 16; z <= cz + 92; z++) {
            for (int x = cx - 3; x <= cx + 3; x++) {
                if (!s.inside(x, z)) {
                    continue;
                }
                s.set(x, gy, z, Blk.DEEPSLATE_BRICKS);
                for (int y = gy + 1; y <= gy + 6; y++) {
                    s.set(x, y, z, Blk.AIR);
                }
            }
            if ((z - cz) % 10 == 0) {
                put(s, cx - 3, gy + 1, z, Blk.LANTERN);
                put(s, cx + 3, gy + 1, z, Blk.LANTERN);
            }
        }
        // gate at the mouth
        int gz = cz + 80;
        for (int y = gy + 1; y <= gy + 8; y++) {
            put(s, cx - 4, y, gz, Blk.DEEPSLATE_BRICKS);
            put(s, cx + 4, y, gz, Blk.DEEPSLATE_BRICKS);
        }
        s.fill(cx - 4, gy + 8, gz, cx + 4, gy + 8, gz, Blk.CHISELED_STONE_BRICKS);
        put(s, cx - 4, gy + 9, gz, Blk.SOUL_LANTERN);
        put(s, cx + 4, gy + 9, gz, Blk.SOUL_LANTERN);
    }

    // ---------------------------------------------------------------------------------------------
    // entrance gate to Ramiris' labyrinth
    // ---------------------------------------------------------------------------------------------

    private static void labyrinthGate(Sink s, int cx, int cz, int gy, Random r) {
        clear(s, cx, cz, 34, gy, 40);
        for (int dx = -19; dx <= 19; dx++) {
            for (int dz = -19; dz <= 19; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > 18.5) {
                    continue;
                }
                Blk b;
                if (dist >= 16.5) {
                    b = Blk.CHISELED_STONE_BRICKS;
                } else {
                    int v = r.nextInt(10);
                    b = v < 6 ? Blk.STONE_BRICKS : (v < 8 ? Blk.MOSSY_STONE_BRICKS : Blk.CRACKED_STONE_BRICKS);
                }
                put(s, cx + dx, gy, cz + dz, b);
            }
        }
        // ruined pillars
        for (int k = 0; k < 12; k++) {
            double a = Math.PI * 2 * k / 12;
            int px = cx + (int) Math.round(Math.cos(a) * 15);
            int pz = cz + (int) Math.round(Math.sin(a) * 15);
            int h = 4 + r.nextInt(6);
            for (int y = gy + 1; y <= gy + h; y++) {
                put(s, px, y, pz, y == gy + h && r.nextBoolean() ? Blk.CRACKED_STONE_BRICKS : Blk.STONE_BRICKS);
            }
            if (k % 3 == 0) {
                put(s, px, gy + h + 1, pz, Blk.LANTERN);
            }
        }
        // the gate: obsidian frame with a purple "portal"
        for (int y = gy + 1; y <= gy + 9; y++) {
            for (int x = cx - 3; x <= cx + 3; x++) {
                boolean frame = x == cx - 3 || x == cx + 3 || y == gy + 9;
                put(s, x, y, cz, frame ? (y == gy + 9 ? Blk.CRYING_OBSIDIAN : Blk.OBSIDIAN) : Blk.PURPLE_GLASS);
            }
        }
        for (int x = cx - 5; x <= cx + 5; x++) {
            put(s, x, gy + 1, cz + 1, Blk.CHISELED_STONE_BRICKS);
            put(s, x, gy + 1, cz - 1, Blk.CHISELED_STONE_BRICKS);
        }
        put(s, cx - 4, gy + 2, cz, Blk.SOUL_LANTERN);
        put(s, cx + 4, gy + 2, cz, Blk.SOUL_LANTERN);
    }
}
