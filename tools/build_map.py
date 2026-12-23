#!/usr/bin/env python3
"""Converts tools/region_map.png into src/main/resources/tensura_world_map.bin.

region_map.png is a square image (1200x1200 by default) that is painted with flat colours,
one colour per kingdom (see PALETTE).  You can edit it in any paint program (keep the exact
colours!) and run this script again to change borders, coasts or add land.

    pip install pillow numpy scipy
    python tools/build_map.py

The map covers exactly MAP_BLOCKS x MAP_BLOCKS blocks.  The world origin (0,0) is placed on the
centre of the Jura forest (Tempest), so players spawn in the middle of the great forest.
"""
import gzip, os, struct, sys
import numpy as np
from PIL import Image
from scipy import ndimage as ndi

MAP_BLOCKS = 50000.0

# id: (name, colour, base height above sea, noise amplitude, ridge mix 0..1)
REGIONS = {
    0:  ("ocean",       (40, 70, 140),    0,   0, 0.00),
    1:  ("jura",        (20, 120, 40),   14,  38, 0.15),
    2:  ("dwargon",     (130, 90, 60),   55, 215, 0.90),
    3:  ("ice",         (220, 240, 250), 30, 120, 0.60),
    4:  ("empire",      (200, 180, 60),  24,  60, 0.30),
    5:  ("falmuth",     (150, 200, 100), 12,  36, 0.12),
    6:  ("ingrassia",   (120, 180, 90),  10,  30, 0.10),
    7:  ("brumund",     (200, 120, 60),  12,  32, 0.12),
    8:  ("western",     (90, 200, 90),    9,  30, 0.10),
    9:  ("ruberion",    (230, 160, 200), 22,  55, 0.40),
    10: ("barren",      (210, 170, 90),  14,  46, 0.35),
    11: ("sarion",      (90, 60, 110),    6,  20, 0.00),
    12: ("ulgrasia",    (180, 200, 60),   8,  22, 0.10),
    13: ("frumbrosia",  (250, 230, 120), 18,  40, 0.30),
    14: ("yuuraazania", (220, 120, 40),  14,  36, 0.25),
    15: ("shitav",      (120, 40, 60),   18,  44, 0.40),
    16: ("dragons",     (180, 60, 30),   50, 130, 0.70),
    17: ("eldorado",    (40, 200, 150),  12,  34, 0.20),
}
# extra mountain at the Dwargon volcano (pixel position in the 1200x1200 image), sigma in pixels
DWARGON_PEAK = (795.0, 481.0, 36.0, 90.0, 90.0)  # x, y, sigma, +base, +amp
AMP_SCALE = 2.0                                   # amp is stored as amp/AMP_SCALE in one byte
CLOSE_RADIUS = 4                                  # px: sea channels narrower than ~2x this are filled (they stay dry)
SMOOTH_SIGMA = 14.0                               # blends the region parameters over ~580 blocks


def smooth_param(values, land):
    num = ndi.gaussian_filter(values * land, SMOOTH_SIGMA)
    den = ndi.gaussian_filter(land.astype(float), SMOOTH_SIGMA)
    out = num / np.maximum(den, 1e-3)
    out[~land] = 0
    return out


def main(src, dst):
    im = np.asarray(Image.open(src).convert("RGB")).astype(int)
    h, w, _ = im.shape
    ids = list(REGIONS)
    pal = np.array([REGIONS[i][1] for i in ids])
    dist = ((im[:, :, None, :] - pal[None, None, :, :]) ** 2).sum(-1)
    reg = np.array(ids, dtype=np.uint8)[dist.argmin(-1)]
    land = reg > 0
    # fill narrow sea channels / tiny lakes: Minecraft aquifers leave them dry
    yy0, xx0 = np.ogrid[-CLOSE_RADIUS:CLOSE_RADIUS + 1, -CLOSE_RADIUS:CLOSE_RADIUS + 1]
    disk = (xx0 * xx0 + yy0 * yy0) <= CLOSE_RADIUS * CLOSE_RADIUS
    pad = CLOSE_RADIUS + 2
    closed = ndi.binary_closing(np.pad(land, pad), structure=disk)[pad:-pad, pad:-pad]
    add = closed & ~land
    if add.any():
        idx = ndi.distance_transform_edt(~land, return_distances=False, return_indices=True)
        reg = np.where(add, reg[idx[0], idx[1]], reg).astype(np.uint8)
        land = reg > 0

    sd = np.where(land, ndi.distance_transform_edt(land) - 0.5, -(ndi.distance_transform_edt(~land) - 0.5))
    sd = ndi.gaussian_filter(sd, 1.2)
    sdf = np.clip(128 + sd * 3.0, 0, 255).astype(np.uint8)

    base = np.zeros((h, w)); amp = np.zeros((h, w)); ridge = np.zeros((h, w))
    for i, (_, _, b, a, r) in REGIONS.items():
        m = reg == i
        base[m] = b; amp[m] = a; ridge[m] = r
    base = smooth_param(base, land); amp = smooth_param(amp, land); ridge = smooth_param(ridge, land)
    px, py, sg, db, da = DWARGON_PEAK
    yy, xx = np.mgrid[0:h, 0:w]
    bump = np.exp(-((xx - px) ** 2 + (yy - py) ** 2) / (2 * sg * sg)) * land
    base += db * bump; amp += da * bump

    jy, jx = np.nonzero(reg == 1)
    origin_x, origin_y = float(jx.mean()), float(jy.mean())
    bpp = MAP_BLOCKS / w

    planes = [reg, sdf, np.clip(base, 0, 255).astype(np.uint8), np.clip(amp / AMP_SCALE, 0, 255).astype(np.uint8),
              np.clip(ridge * 255, 0, 255).astype(np.uint8)]
    with gzip.open(dst, "wb", compresslevel=9) as f:
        f.write(struct.pack(">iiiiff", 0x544D4150, w, h, 0, 0, 0)[:12])   # magic, w, h
        f.write(struct.pack(">fff", bpp, origin_x, origin_y))
        for p in planes:
            f.write(np.ascontiguousarray(p).tobytes())
    print("wrote", dst, os.path.getsize(dst), "bytes; origin px", origin_x, origin_y, "blocks/px", bpp)


if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, "region_map.png"),
         sys.argv[2] if len(sys.argv) > 2 else os.path.join(here, "..", "src", "main", "resources", "tensura_world_map.bin"))
