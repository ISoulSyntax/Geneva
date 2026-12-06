"""Original 16px charred wood textures; stdlib only, deterministic."""
from pathlib import Path
import math
import random
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/textures/block"


def png(name, kind):
    rng = random.Random(927 + kind)
    rows = bytearray()
    for y in range(16):
        rows.append(0)
        for x in range(16):
            noise = rng.randrange(-5, 6)
            if kind == 0:
                grain = math.sin(x * 2.7 + math.sin(y * .8) * .5)
                value = 30 + int(grain * 9) + noise
                if x in (3, 10) and y % 7 < 5:
                    value = 10 + noise
            elif kind == 1:
                ring = int(math.hypot(x - 7.5, y - 7.5)) % 3
                value = 22 + ring * 7 + noise
                if abs(x - y) < 1 and x > 8:
                    value = 9
            else:
                value = 31 + int(math.sin(x * .9 + y // 4) * 5) + noise
                if y % 4 == 0 or (x + (y // 4 % 2) * 8) % 16 == 0:
                    value = 12 + noise
            rows.extend((max(0, value + 3), max(0, value + 1), max(0, value - 1), 255))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    ROOT.mkdir(parents=True, exist_ok=True)
    (ROOT / (name + ".png")).write_bytes(
        b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(bytes(rows))) + chunk(b"IEND", b""))


if __name__ == "__main__":
    for i, name in enumerate(("charred_log", "charred_log_top", "charred_planks")):
        png(name, i)
