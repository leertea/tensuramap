package com.tensuraworld.landmark;

/** Where the builders write their blocks. Directions: 0 = north (-z), 1 = east (+x), 2 = south (+z), 3 = west (-x). */
public interface Sink {
    void set(int x, int y, int z, Blk b);

    /** facing = the direction the stair rises towards (like the facing of a placed stair). */
    void stairs(int x, int y, int z, Stair s, int facing, boolean top);

    /** facing = the side the ladder faces (it is attached to the block behind it). */
    void ladder(int x, int y, int z, int facing);

    void hangingLantern(int x, int y, int z, boolean soul);

    /** Is this column part of the area that is currently written (the chunk)? */
    boolean inside(int x, int z);

    default void fill(int x0, int y0, int z0, int x1, int y1, int z1, Blk b) {
        int ax = Math.min(x0, x1);
        int bx = Math.max(x0, x1);
        int az = Math.min(z0, z1);
        int bz = Math.max(z0, z1);
        int ay = Math.min(y0, y1);
        int by = Math.max(y0, y1);
        for (int x = ax; x <= bx; x++) {
            for (int z = az; z <= bz; z++) {
                if (!inside(x, z)) {
                    continue;
                }
                for (int y = ay; y <= by; y++) {
                    set(x, y, z, b);
                }
            }
        }
    }
}
