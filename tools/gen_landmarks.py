#!/usr/bin/env python3
"""Chooses the places of the important landmarks and writes
  src/main/resources/tensura_world_landmarks.txt   (read by the mod)
  LANDMARKS.md                                     (list with coordinates and /tp commands)
  landmarks_map.png                                (map with all places marked)
Run after tools/build_map.py:  python tools/gen_landmarks.py
Positions are given in pixels of the original anime map (1199x848), see ORIG below."""
import gzip, os, random, struct, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage as ndi

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources")
d = gzip.open(os.path.join(RES, "tensura_world_map.bin")).read()
W, H = struct.unpack(">ii", d[4:12])
BPP, OX, OY = struct.unpack(">fff", d[12:24])
reg = np.frombuffer(d[24:24 + W * H], np.uint8).reshape(H, W)
REGION = {"jura": 1, "dwargon": 2, "empire": 4, "western": 8, "sarion": 11, "eldorado": 17}
YOFF = 176  # canvas y = original y + 176 (canvas x = original x)


def to_blocks(px, py):
    return int(round((px - OX) * BPP)), int(round((py - OY) * BPP))


# Optional: terrain heights (lines "x z height" in blocks) made by the Java probe, so that dwarf places
# are put on the flanks of the mountains and not on the snowy peaks.
HEIGHTS = {}
if "--heights" in sys.argv:
    for ln in open(sys.argv[sys.argv.index("--heights") + 1]):
        a_, b_, c_ = ln.split()
        HEIGHTS[(int(a_), int(b_))] = float(c_)


def height_at(px, py):
    return HEIGHTS.get(to_blocks(px, py))


def pick(region, ox, oy, margin, hmax=None):
    """Nearest pixel to the wanted spot that lies inside the region with at least `margin` pixels to its border."""
    inside = reg == REGION[region]
    dist = ndi.distance_transform_edt(inside)
    ys, xs = np.nonzero(dist >= margin)
    if hmax is not None and HEIGHTS:
        keep = [i for i in range(len(xs)) if (height_at(xs[i], ys[i]) or 0) <= hmax]
        xs, ys = xs[keep], ys[keep]
    k = np.argmin((xs - ox) ** 2 + (ys - (oy + YOFF)) ** 2)
    return int(xs[k]), int(ys[k])


sites = []  # (type, label, px, py, colour)
def add(t, label, region, ox, oy, margin, colour, hmax=None):
    px, py = pick(region, ox, oy, margin, hmax)
    sites.append((t, label, px, py, colour))

add("veldora", "Veldoras Höhle", "jura", 805, 440, 9, (170, 60, 220))
add("elf_village", "Elfendorf (Zauberdynastie Sarion)", "sarion", 625, 590, 8, (60, 220, 90))
add("castle_west", "Westliche Nationen (Stadt)", "western", 545, 478, 8, (255, 255, 255))
add("castle_east", "Östliches Reich (Stadt)", "empire", 1010, 258, 8, (255, 90, 60))
add("castle_dwarf", "Dwargon (Zwergenstadt)", "dwargon", 795, 366, 6, (255, 170, 30), hmax=190)
add("labyrinth_gate", "Eingang Ramiris Labyrinth", "eldorado", 335, 700, 7, (40, 220, 255))

# many dwarf villages on the flanks of the Dwargon mountain
inside = reg == REGION["dwargon"]
dist = ndi.distance_transform_edt(inside)
peak = (795.0, 481.0)
cands = [(x, y) for y, x in zip(*np.nonzero(dist >= 6))
         if 16 <= np.hypot(x - peak[0], y - peak[1]) <= 62]
if "--dump" in sys.argv:
    with open(sys.argv[sys.argv.index("--dump") + 1], "w") as f:
        for y, x in zip(*np.nonzero(dist >= 5)):
            bx, bz = to_blocks(x, y)
            f.write(f"{bx} {bz}\n")
    raise SystemExit
if HEIGHTS:
    cands = [(x, y) for x, y in cands if 120 <= (height_at(x, y) or 0) <= 270]
random.Random(11).shuffle(cands)
chosen = []
for x, y in cands:
    if len(chosen) >= 12:
        break
    near = [(s[2], s[3]) for s in sites] + chosen
    if all(np.hypot(x - a, y - b) >= 14 for a, b in near):
        chosen.append((x, y))
for i, (x, y) in enumerate(chosen):
    sites.append(("dwarf_village", f"Zwergendorf {i + 1}", x, y, (255, 200, 120)))

lines = ["# type x z seed  (made by tools/gen_landmarks.py)"]
md = ["# Wichtige Orte der Tensura-Welt", "",
      "| Ort | X | Z | Teleport |", "|---|---|---|---|"]
for i, (t, label, px, py, col) in enumerate(sites):
    x, z = to_blocks(px, py)
    lines.append(f"{t} {x} {z} {1000 + i * 7919}")
    md.append(f"| {label} | {x} | {z} | `/tp @s {x} 260 {z}` |")
tx, tz = to_blocks(775, 646)
md.append(f"| Tempest (Rimurus Stadt, nur Markierung) | {tx} | {tz} | `/tp @s {tx} 200 {tz}` |")
px_, pz_ = to_blocks(795, 481)
md.append(f"| Dwargon-Vulkan (höchster Gipfel) | {px_} | {pz_} | `/tp @s {px_} 600 {pz_}` |")
open(os.path.join(RES, "tensura_world_landmarks.txt"), "w").write("\n".join(lines) + "\n")
open(os.path.join(HERE, "..", "LANDMARKS.md"), "w", encoding="utf-8").write("\n".join(md) + "\n")

# ---- preview map ----
COL = {0: (40, 70, 140), 1: (30, 120, 50), 2: (130, 100, 80), 3: (225, 240, 250), 4: (170, 150, 60), 5: (150, 200, 100),
       6: (120, 180, 90), 7: (200, 130, 70), 8: (110, 190, 100), 9: (225, 165, 200), 10: (215, 180, 100), 11: (100, 80, 120),
       12: (180, 200, 70), 13: (240, 225, 130), 14: (220, 130, 50), 15: (120, 50, 70), 16: (170, 70, 40), 17: (60, 190, 150)}
S = 1.6
x0, x1, y0, y1 = 30, 1170, 210, 990
img = np.zeros((H, W, 3), np.uint8)
for k, c in COL.items():
    img[reg == k] = c
im = Image.fromarray(img).crop((x0, y0, x1, y1)).resize((int((x1 - x0) * S), int((y1 - y0) * S)), Image.NEAREST)
dr = ImageDraw.Draw(im)
font = None
for cand in ("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "DejaVuSans.ttf", "arial.ttf", "C:/Windows/Fonts/arial.ttf"):
    try:
        font = ImageFont.truetype(cand, 15)
        break
    except OSError:
        pass
if font is None:
    font = ImageFont.load_default()
for t, label, px, py, col in sites:
    cx, cy = (px - x0) * S, (py - y0) * S
    r = 9 if t != "dwarf_village" else 6
    dr.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col, outline=(0, 0, 0), width=2)
    if t != "dwarf_village":
        dr.text((cx + 12, cy - 8), label, fill=(0, 0, 0), font=font, stroke_width=3, stroke_fill=(255, 255, 255))
for lab, (ox_, oy_), col in (("Tempest", (775, 646), (255, 255, 0)), ("Dwargon-Vulkan", (795, 481), (255, 60, 60))):
    cx, cy = (ox_ - x0) * S, (oy_ - y0) * S
    dr.polygon([(cx, cy - 10), (cx + 9, cy + 7), (cx - 9, cy + 7)], fill=col, outline=(0, 0, 0))
    dr.text((cx + 12, cy - 8), lab, fill=(0, 0, 0), font=font, stroke_width=3, stroke_fill=(255, 255, 255))
im.save(os.path.join(HERE, "..", "landmarks_map.png"))
print(len(sites), "sites")
for t, label, px, py, col in sites:
    print(f"{label:34s} {to_blocks(px, py)}")
