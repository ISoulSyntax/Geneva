"""Create-derived material art, vanilla ore backgrounds and aluminium machine UVs.

Run from the project root. Pillow is only a development-time asset generator dependency.
"""
import json
import zipfile
from io import BytesIO
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/cbc_gc"
DATA = ROOT / "src/main/resources/data/cbc_gc"
MATERIALS = ("washed_bauxite", "alumina", "aluminum_plate", "rock_salt",
             "purified_salt", "starch", "cellulose", "glucose")

def reference(namespace, name):
    jar = (ROOT / "run/client/mods/create-1.21.1-6.0.10.jar" if namespace == "create"
           else ROOT / ".gradle/caches/minecraft/versions/1.21.1/client.jar")
    with zipfile.ZipFile(jar) as archive:
        return Image.open(BytesIO(archive.read(f"assets/{namespace}/textures/{name}.png"))).convert("RGBA")


def tint(image, low, high):
    result = image.copy()
    result.putdata([tuple(round(lo+(hi-lo)*((r*3+g*6+b)/2550)) for lo,hi in zip(low,high))+(a,)
                    for r,g,b,a in image.getdata()])
    return result


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def material(name):
    # Keep Create silhouettes, resolution, shading and alpha, not bespoke bottles.
    if name == "aluminum_plate":
        image = tint(reference("create", "item/iron_sheet"), (60, 75, 85), (236, 245, 249))
    elif name in ("washed_bauxite", "rock_salt"):
        image = tint(reference("create", "item/crushed_raw_aluminum"),
                     (88, 52, 35) if name == "washed_bauxite" else (105, 109, 113),
                     (239, 177, 115) if name == "washed_bauxite" else (252, 248, 235))
    else:
        low, high = {
            "alumina": ((119, 125, 132), (255, 255, 255)),
            "purified_salt": ((113, 132, 143), (245, 253, 255)),
            "starch": ((145, 137, 115), (255, 253, 233)),
            "cellulose": ((123, 130, 111), (242, 249, 225)),
            "glucose": ((155, 141, 111), (255, 249, 225)),
        }[name]
        image = tint(reference("create", "item/wheat_flour"), low, high)
    image.save(ASSETS / f"textures/item/{name}.png")
    write_json(ASSETS / f"models/item/{name}.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": f"cbc_gc:item/{name}"}})


def block_texture(name):
    if name == "aluminum_casing":
        image = reference("create", "block/andesite_casing")
        metal = tint(image, (62, 80, 94), (238, 247, 251))
        for y in range(16):
            for x in range(16):
                if x in (0,1,14,15) or y in (0,1,14,15):
                    image.putpixel((x,y), metal.getpixel((x,y)))
        # Keep Create's entire 8x8 CT layout, including corner/diagonal cases.
        connected = reference("create", "block/andesite_casing_connected")
        metal = tint(connected, (62, 80, 94), (238, 247, 251))
        for y in range(connected.height):
            for x in range(connected.width):
                r,g,b,a = connected.getpixel((x,y))
                if a and max(r,g,b)-min(r,g,b) <= 12:
                    connected.putpixel((x,y), metal.getpixel((x,y)))
        connected.save(ASSETS / "textures/block/aluminum_casing_connected.png")
    else:
        dark = name.startswith("deepslate")
        image = reference("minecraft", "block/deepslate" if dark else "block/stone")
        # Same mineral overlay on both *unaltered* vanilla backgrounds.
        for x,y in ((2,3),(10,2),(6,8),(2,12),(11,11)):
            for dx,dy,color in ((0,0,(247,244,226)),(1,0,(222,224,216)),
                                (-1,1,(170,181,180)),(0,1,(226,231,221)),
                                (1,1,(196,208,206)),(0,2,(139,156,162))):
                image.putpixel((x+dx,y+dy),color+(255,))
    image.save(ASSETS / f"textures/block/{name}.png")
    write_json(ASSETS / f"models/block/{name}.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": f"cbc_gc:block/{name}"}})
    write_json(ASSETS / f"models/item/{name}.json", {"parent": f"cbc_gc:block/{name}"})
    write_json(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": f"cbc_gc:block/{name}"}}})
    if name == "aluminum_casing":
        entries = [{"type": "minecraft:item", "name": f"cbc_gc:{name}"}]
    else:
        entries = [{
            "type": "minecraft:alternatives",
            "children": [
                {"type": "minecraft:item", "name": f"cbc_gc:{name}", "conditions": [{
                    "condition": "minecraft:match_tool", "predicate": {"predicates": {
                        "minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]
                    }}
                }]},
                {"type": "minecraft:item", "name": "cbc_gc:rock_salt", "functions": [
                    {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 4}},
                    {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                    {"function": "minecraft:explosion_decay"}
                ]}
            ]
        }]
    write_json(DATA / f"loot_table/blocks/{name}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": entries, "conditions": [{"condition": "minecraft:survives_explosion"}]}],
        "random_sequence": f"cbc_gc:blocks/{name}"
    })


def machines():
    originals = ROOT / "tools/asset_sources/aluminum_machines"
    originals.mkdir(parents=True, exist_ok=True)
    for name in ("aluminum_basin", "aluminum_basin_canal", "aluminum_mixer_head",
                 "aluminum_mixer_cog", "aluminum_mixer_side", "aluminum_mixer_inner", "aluminum_mixer_top"):
        path = ASSETS / f"textures/block/{name}.png"
        baseline = originals / f"{name}.png"
        if not baseline.exists():
            baseline.write_bytes(path.read_bytes())
        image = Image.open(baseline).convert("RGBA")
        pixels = []
        for r, g, b, a in image.getdata():
            v = (r*3+g*6+b)//10
            if a and max(r, g, b)-min(r, g, b) < 38 and v > 35:
                light = min(239, int(v*.72+63))
                r, g, b = max(0, light-5), min(255, light+2), min(255, light+11)
            pixels.append((r, g, b, a))
        image.putdata(pixels)
        image.save(path)


if __name__ == "__main__":
    for material_name in MATERIALS:
        material(material_name)
    for block_name in ("aluminum_casing", "rock_salt_ore", "deepslate_rock_salt_ore"):
        block_texture(block_name)
    machines()
    print("Generated 8 material icons, 3 block sets and 7 aluminium machine textures.")
