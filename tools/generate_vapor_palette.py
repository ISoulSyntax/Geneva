"""Bake existing gas colours into sprites, preserving the original smoke and alpha (stdlib only)."""
from pathlib import Path
import json
import re
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/cbc_gc"


def decode_rgba(path):
    raw = path.read_bytes()
    width, height, depth, kind, compression, filtering, interlace = struct.unpack(">IIBBBBB", raw[16:29])
    assert (depth, kind, compression, filtering, interlace) == (8, 6, 0, 0, 0)
    pos, data = 8, bytearray()
    while pos < len(raw):
        size = struct.unpack(">I", raw[pos:pos+4])[0]
        if raw[pos+4:pos+8] == b"IDAT":
            data.extend(raw[pos+8:pos+8+size])
        pos += size + 12
    stream = zlib.decompress(data)
    stride = width * 4
    previous = bytearray(stride)
    result = bytearray()
    for y in range(height):
        start = y * (stride + 1)
        mode = stream[start]
        row = bytearray(stream[start+1:start+1+stride])
        for x in range(stride):
            left = row[x-4] if x >= 4 else 0
            up = previous[x]
            corner = previous[x-4] if x >= 4 else 0
            if mode == 0:
                predictor = 0
            elif mode == 1:
                predictor = left
            elif mode == 2:
                predictor = up
            elif mode == 3:
                predictor = (left + up) // 2
            elif mode == 4:
                p = left + up - corner
                distances = (abs(p-left), abs(p-up), abs(p-corner))
                predictor = (left, up, corner)[distances.index(min(distances))]
            else:
                raise ValueError(mode)
            row[x] = (row[x] + predictor) & 255
        result.extend(row)
        previous = row
    return width, height, result


def write_png(path, width, height, rgba):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))
    data = b"".join(b"\0" + rgba[y*width*4:(y+1)*width*4] for y in range(height))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(data, 9)) + chunk(b"IEND", b""))


def generate():
    java = ROOT / "src/main/java/net/mcreator/cbcgc/particle/CbcGcVaporPalette.java"
    colors = re.findall(r"0x([0-9A-F]{6})", java.read_text(encoding="utf-8"))
    width, height, source = decode_rgba(ASSETS / "textures/particle/vapor.png")
    textures = []
    for color in colors:
        rgb = bytes.fromhex(color)
        tinted = bytearray(source)
        for i in range(0, len(source), 4):
            for channel in range(3):
                tinted[i+channel] = round(source[i+channel] * rgb[channel] / 255)
        name = "vapor_" + color.lower()
        write_png(ASSETS / ("textures/particle/" + name + ".png"), width, height, tinted)
        textures.append("cbc_gc:" + name)
    (ASSETS / "particles/vapor.json").write_text(json.dumps({"textures": textures}, indent=2) + "\n", encoding="utf-8")
    print(f"Generated {len(textures)} gas sprites; original shape/alpha preserved")


if __name__ == "__main__":
    generate()
