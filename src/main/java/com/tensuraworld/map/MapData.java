package com.tensuraworld.map;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.zip.GZIPInputStream;

/**
 * The Tensura continent map, loaded from tensura_world_map.bin (made by tools/build_map.py).
 *
 * Pixel (px, py) coordinates are continuous: pixel i covers [i, i+1).
 * World block (0, 0) lies on {@link #originX}/{@link #originY}, the centre of the Jura forest.
 */
public final class MapData {
    /** Side length of the square map in blocks. */
    public static final double MAP_SIZE = 50_000.0;
    /** Distance (in blocks) from the map edge where the normal world generation takes over. */
    public static final double OCEAN_RING = 20_000.0;
    /** Length of the transition from map ocean to normal terrain. */
    public static final double BLEND = 800.0;

    private static final String RESOURCE = "/tensura_world_map.bin";
    private static volatile MapData instance;

    public final int w;
    public final int h;
    public final double bpp;
    public final double originX;
    public final double originY;
    private final byte[] region;
    private final byte[] sdf;
    private final byte[] base;
    private final byte[] amp;
    private final byte[] ridge;

    private MapData(int w, int h, double bpp, double originX, double originY,
                    byte[] region, byte[] sdf, byte[] base, byte[] amp, byte[] ridge) {
        this.w = w;
        this.h = h;
        this.bpp = bpp;
        this.originX = originX;
        this.originY = originY;
        this.region = region;
        this.sdf = sdf;
        this.base = base;
        this.amp = amp;
        this.ridge = ridge;
    }

    public static MapData get() {
        MapData m = instance;
        if (m == null) {
            synchronized (MapData.class) {
                m = instance;
                if (m == null) {
                    m = load();
                    instance = m;
                }
            }
        }
        return m;
    }

    private static MapData load() {
        try (InputStream raw = MapData.class.getResourceAsStream(RESOURCE)) {
            if (raw == null) {
                throw new IllegalStateException("Tensura World: resource " + RESOURCE + " is missing from the mod jar");
            }
            DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 1 << 16));
            if (in.readInt() != 0x544D4150) {
                throw new IOException("Tensura World: map file has a wrong header");
            }
            int w = in.readInt();
            int h = in.readInt();
            double bpp = in.readFloat();
            double ox = in.readFloat();
            double oy = in.readFloat();
            int n = w * h;
            byte[] reg = new byte[n];
            byte[] sd = new byte[n];
            byte[] bs = new byte[n];
            byte[] am = new byte[n];
            byte[] rg = new byte[n];
            in.readFully(reg);
            in.readFully(sd);
            in.readFully(bs);
            in.readFully(am);
            in.readFully(rg);
            return new MapData(w, h, bpp, ox, oy, reg, sd, bs, am, rg);
        } catch (IOException e) {
            throw new UncheckedIOException("Tensura World: could not read the map file", e);
        }
    }

    // ---- coordinate conversion -------------------------------------------------------------

    public double px(double blockX) {
        return originX + blockX / bpp;
    }

    public double py(double blockZ) {
        return originY + blockZ / bpp;
    }

    public double minX() {
        return -originX * bpp;
    }

    public double maxX() {
        return (w - originX) * bpp;
    }

    public double minZ() {
        return -originY * bpp;
    }

    public double maxZ() {
        return (h - originY) * bpp;
    }

    /** Distance in blocks from the map square (0 anywhere inside it). */
    public double outsideDistance(double x, double z) {
        double dx = Math.max(Math.max(minX() - x, x - maxX()), 0.0);
        double dz = Math.max(Math.max(minZ() - z, z - maxZ()), 0.0);
        if (dx == 0.0 && dz == 0.0) {
            return 0.0;
        }
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ---- sampling ----------------------------------------------------------------------------

    private static int at(byte[] a, int w, int h, int x, int y) {
        if (x < 0) {
            x = 0;
        } else if (x >= w) {
            x = w - 1;
        }
        if (y < 0) {
            y = 0;
        } else if (y >= h) {
            y = h - 1;
        }
        return a[y * w + x] & 0xFF;
    }

    private double bilinear(byte[] a, double px, double py) {
        double fx = px - 0.5;
        double fy = py - 0.5;
        int x0 = (int) Math.floor(fx);
        int y0 = (int) Math.floor(fy);
        double tx = fx - x0;
        double ty = fy - y0;
        double v00 = at(a, w, h, x0, y0);
        double v10 = at(a, w, h, x0 + 1, y0);
        double v01 = at(a, w, h, x0, y0 + 1);
        double v11 = at(a, w, h, x0 + 1, y0 + 1);
        double top = v00 + (v10 - v00) * tx;
        double bottom = v01 + (v11 - v01) * tx;
        return top + (bottom - top) * ty;
    }

    /** Region id at a pixel (0 = ocean). */
    public int regionAt(double px, double py) {
        return at(region, w, h, (int) Math.floor(px), (int) Math.floor(py));
    }

    /** First non-ocean region found around the pixel, or 0. */
    public int nearestLandRegion(double px, double py) {
        for (int r = 1; r <= 4; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    int id = regionAt(px + dx, py + dy);
                    if (id != 0) {
                        return id;
                    }
                }
            }
        }
        return 0;
    }

    /** Signed distance to the coast in blocks: positive on land, negative at sea. */
    public double sdfBlocks(double px, double py) {
        return (bilinear(sdf, px, py) - 128.0) / 3.0 * bpp;
    }

    /** Typical land height above sea level in blocks. */
    public double baseAt(double px, double py) {
        return bilinear(base, px, py);
    }

    /** Height noise amplitude in blocks. */
    public double ampAt(double px, double py) {
        return bilinear(amp, px, py) * 2.0;
    }

    /** 0 = rolling hills, 1 = sharp mountain ridges. */
    public double ridgeAt(double px, double py) {
        return bilinear(ridge, px, py) / 255.0;
    }
}
