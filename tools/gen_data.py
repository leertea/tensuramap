#!/usr/bin/env python3
"""Writes the biome tags and the world preset into src/main/resources/data.
The FIRST biome in each list is the main biome of that kingdom. Entries with a mod prefix are optional
(skipped when the mod/biome does not exist), so the world also works without Tensura installed.
Edit BIOMES, run `python tools/gen_data.py`, push to GitHub."""
import json, os
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data")
M = lambda n: "minecraft:" + n
T = lambda n: "tensura:" + n

BIOMES = {
 "jura":        [T("ancient_forest"), M("forest"), M("dark_forest"), M("birch_forest"), M("meadow")],
 "dwargon":     [M("windswept_hills"), M("stony_peaks"), M("windswept_gravelly_hills"), M("windswept_forest")],
 "dwargon_peaks": [M("jagged_peaks"), M("stony_peaks")],
 "ice":         [M("snowy_plains"), M("snowy_taiga"), M("ice_spikes"), M("grove")],
 "ice_peaks":   [M("frozen_peaks"), M("jagged_peaks")],
 "empire":      [M("taiga"), M("old_growth_pine_taiga"), M("windswept_forest"), M("plains")],
 "falmuth":     [M("plains"), M("meadow"), M("forest"), M("sunflower_plains")],
 "ingrassia":   [M("plains"), M("flower_forest"), M("meadow")],
 "brumund":     [M("forest"), M("plains"), M("birch_forest")],
 "western":     [M("plains"), M("birch_forest"), M("meadow"), M("forest")],
 "ruberion":    [M("cherry_grove"), M("meadow"), M("plains")],
 "barren":      [T("barren_lands"), M("desert"), T("desert_of_death"), M("badlands")],
 "sarion":      [T("miasmic_plains"), M("swamp"), M("dark_forest"), M("mangrove_swamp")],
 "ulgrasia":    [M("jungle"), M("sparse_jungle"), M("bamboo_jungle")],
 "frumbrosia":  [M("savanna"), M("savanna_plateau"), M("sparse_jungle"), M("plains")],
 "yuuraazania": [M("savanna"), M("sparse_jungle"), M("forest"), M("windswept_savanna")],
 "shitav":      [T("miasmic_plains"), M("dark_forest"), M("swamp")],
 "dragons":     [T("desert_of_death"), M("badlands"), M("windswept_hills"), M("eroded_badlands")],
 "eldorado":    [M("jungle"), M("bamboo_jungle"), M("sparse_jungle"), M("mangrove_swamp")],
 "beach":       [M("beach")],
 "snowy_beach": [M("snowy_beach")],
 "river":       [M("river")],
 "frozen_river":[M("frozen_river")],
 "ocean_shallow":      [M("ocean")],
 "ocean_shallow_cold": [M("cold_ocean"), M("frozen_ocean")],
 "ocean_shallow_warm": [M("lukewarm_ocean"), M("warm_ocean")],
 "ocean_deep":         [M("deep_ocean")],
 "ocean_deep_cold":    [M("deep_cold_ocean"), M("deep_frozen_ocean")],
 "ocean_deep_warm":    [M("deep_lukewarm_ocean"), M("deep_ocean")],
}

def write(path, obj):
    path = os.path.join(ROOT, path); os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: json.dump(obj, f, indent=2); f.write("\n")

for key, ids in BIOMES.items():
    vals = [i if i.startswith("minecraft:") else {"id": i, "required": False} for i in ids]
    write(f"tensura_world/tags/worldgen/biome/{key}.json", {"replace": False, "values": vals})

sets = {k: "#tensura_world:" + k for k in BIOMES}
overworld = {"type": "minecraft:overworld", "generator": {
    "type": "tensura_world:tensura", "settings": "minecraft:overworld",
    "biome_source": {"type": "tensura_world:tensura",
                     "outside": {"type": "minecraft:multi_noise", "preset": "minecraft:overworld"},
                     "sets": sets}}}
nether = {"type": "minecraft:the_nether", "generator": {"type": "minecraft:noise", "settings": "minecraft:nether",
          "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}}}
end = {"type": "minecraft:the_end", "generator": {"type": "minecraft:noise", "settings": "minecraft:end",
       "biome_source": {"type": "minecraft:the_end"}}}
write("tensura_world/worldgen/world_preset/tensura.json",
      {"dimensions": {"minecraft:overworld": overworld, "minecraft:the_nether": nether, "minecraft:the_end": end}})
write("minecraft/tags/worldgen/world_preset/normal.json", {"replace": False, "values": ["tensura_world:tensura"]})
print("ok")
