"""Original industrial stand model and data; no external runtime dependencies."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"


def write(path, value):
    dest = ROOT / path
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


elements = []
for start, end, texture in [
    ([1, 0, 1], [15, 2, 15], "iron"),
    ([2, 2, 2], [4, 3, 4], "brass"), ([12, 2, 2], [14, 3, 4], "brass"),
    ([2, 2, 12], [4, 3, 14], "brass"), ([12, 2, 12], [14, 3, 14], "brass"),
    ([6, 2, 6], [10, 14, 10], "iron"),
    ([5, 5, 5], [11, 6, 11], "brass"),
    ([4, 14, 5], [12, 16, 11], "iron"),
    ([4, 16, 5], [5, 18, 11], "brass"), ([11, 16, 5], [12, 18, 11], "brass"),
    ([6, 2, 13], [10, 4, 15], "redstone"),
]:
    elements.append({"from": start, "to": end,
                     "faces": {side: {"texture": "#" + texture} for side in ("down", "up", "north", "south", "west", "east")}})
write("assets/cbc_gc/models/block/flame_stand.json", {
    "parent": "minecraft:block/block",
    "textures": {"particle": "create:block/industrial_iron_block", "iron": "create:block/industrial_iron_block",
                 "brass": "create:block/brass_block", "redstone": "minecraft:block/redstone_block"},
    "elements": elements})
write("assets/cbc_gc/blockstates/flame_stand.json", {"variants": {
    "facing=" + direction: {"model": "cbc_gc:block/flame_stand", "y": rotation}
    for direction, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
write("assets/cbc_gc/models/item/flame_stand.json", {"parent": "cbc_gc:block/flame_stand"})
write("data/cbc_gc/recipe/flame_stand.json", {"type": "minecraft:crafting_shaped", "category": "redstone",
      "pattern": [" I ", "IRI", "B B"], "key": {"I": {"item": "minecraft:iron_ingot"},
      "R": {"item": "minecraft:redstone"}, "B": {"item": "minecraft:iron_bars"}},
      "result": {"id": "cbc_gc:flame_stand", "count": 1}})
write("data/cbc_gc/loot_table/blocks/flame_stand.json", {"type": "minecraft:block", "pools": [{"rolls": 1,
      "entries": [{"type": "minecraft:item", "name": "cbc_gc:flame_stand"}],
      "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
