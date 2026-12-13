"""Original 32px syringe art; tintable blood mask, no image library needed."""
import json
import math
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"


def png(path, pixels):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))
    height, width = len(pixels), len(pixels[0])
    raw = b"".join(b"\0" + bytes(channel for pixel in row for channel in pixel) for row in pixels)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def write(path, data):
    dest = ROOT / path
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def assets():
    body, blood = [], []
    for y in range(32):
        b_row, f_row = [], []
        for x in range(32):
            u = (x - 7.5 - (y - 24.5)) / math.sqrt(2)
            v = (x - 7.5 + (y - 24.5)) / math.sqrt(2)
            a = abs(v)
            base = (0, 0, 0, 0)
            if -4 < u < 3 and a < 1.2:
                base = (190, 206, 210, 255) if v < 0 else (102, 124, 135, 255)
            if -4.5 < u < -2.5 and a < 4:
                base = (220, 225, 215, 255) if a < 3.1 else (60, 78, 84, 255)
            if 3 < u < 20 and a < 4:
                if a > 3 or u < 4 or u > 19:
                    base = (75, 109, 120, 255)
                else:
                    base = (168, 221, 229, 105)
                if -3.05 < v < -2.3:
                    base = (234, 255, 255, 240)
                if u // 3 % 2 == 0 and 1.8 < v < 3:
                    base = (77, 107, 113, 255)
            if 3 < u < 5 and 3 < a < 6:
                base = (217, 227, 220, 255) if a < 5 else (68, 90, 98, 255)
            if 19 < u < 22 and a < 2:
                base = (180, 197, 205, 255) if v < 0 else (86, 115, 128, 255)
            if 21 < u < 30 and a < .7:
                base = (220, 232, 238, 255) if v < 0 else (118, 144, 158, 255)
            # Remove only the lower plunger's grey pixels, not its white pad or translucent glass.
            if y >= 22 and base in ((60, 78, 84, 255), (68, 90, 98, 255),
                                     (102, 124, 135, 255), (190, 206, 210, 255)):
                base = (0, 0, 0, 0)
            # Recolour only opaque fittings, retaining all glass highlights and openings.
            original = base
            if 3 < u < 20 and 3.05 <= a < 4:
                base = (59, 136, 133, 255) if v < 0 else (36, 66, 75, 255)
            if (3 < u < 5 and a < 5.5) or (18.6 < u < 20.25 and a < 4.25):
                base = ((255, 227, 151, 255) if v < -1 else
                        (215, 151, 70, 255) if v < 2 else (122, 74, 46, 255))
            if 5 < u < 18.5 and 2.2 < v < 3 and int(u/1.5)%2 == 0:
                base = (44, 80, 85, 255)
            if 20.25 < u < 22 and a < 2:
                base = (72, 179, 161, 255) if v < 0 else (32, 90, 91, 255)
            if original[3] != 255:
                base = original
            fill = (0, 0, 0, 0)
            if 6 < u < 18.5 and a < 2.15:
                shade = 255 if -.7 < v < .7 else 195 if v < 0 else 110
                if u < 7:
                    shade = min(shade, 145)
                fill = (shade, shade, shade, 255)
            b_row.append(base)
            f_row.append(fill)
        body.append(b_row)
        blood.append(f_row)
    png(ROOT / "assets/cbc_gc/textures/item/syringe.png", body)
    png(ROOT / "assets/cbc_gc/textures/item/syringe_blood.png", blood)
    write("assets/cbc_gc/models/item/syringe.json", {
        "loader": "neoforge:item_layers",
        "parent": "minecraft:item/generated", "textures": {"layer0": "cbc_gc:item/syringe"},
        "overrides": [{"predicate": {"cbc_gc:blood": 1}, "model": "cbc_gc:item/syringe_filled"}]})
    write("assets/cbc_gc/models/item/syringe_filled.json", {
        # Unsorted item layers preserve glass -> contents order independently of the other hand.
        "loader": "neoforge:item_layers",
        "parent": "minecraft:item/generated", "textures": {"layer0": "cbc_gc:item/syringe", "layer1": "cbc_gc:item/syringe_blood"}})
    write("data/cbc_gc/recipe/syringe.json", {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["  N", " G ", "I  "],
        "key": {"N": {"item": "minecraft:iron_nugget"}, "G": {"item": "minecraft:glass_pane"}, "I": {"item": "minecraft:iron_ingot"}},
        "result": {"id": "cbc_gc:syringe", "count": 1}})


if __name__ == "__main__":
    assets()
