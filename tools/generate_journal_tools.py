"""Reproducible, hand-shaded pencil/eraser GUI textures and matching native cursors."""
from pathlib import Path
from PIL import Image, ImageDraw
import random

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/textures/gui"


def pencil():
    image = Image.new("RGBA", (32, 452))
    d = ImageDraw.Draw(image)
    d.rounded_rectangle((5, 2, 26, 34), radius=6, fill="#493127")
    d.rounded_rectangle((7, 3, 24, 30), radius=5, fill="#b87967")
    d.line((10, 7, 10, 25), fill="#e0a38c", width=3)
    d.rectangle((5, 28, 26, 53), fill="#635847")
    d.rectangle((7, 28, 23, 53), fill="#a79b78")
    for y in (30, 34, 47, 51):
        d.line((6, y, 25, y), fill="#dfd0a6")
    d.rectangle((5, 54, 26, 401), fill="#503824")
    d.rectangle((7, 54, 24, 401), fill="#a97632")
    d.rectangle((9, 54, 14, 401), fill="#d2a655")
    d.rectangle((15, 54, 20, 401), fill="#bd8c3d")
    d.line((8, 55, 8, 399), fill="#e7c37a")
    d.line((23, 55, 23, 400), fill="#795026", width=2)
    rng = random.Random(13)
    for _ in range(200):
        x, y = rng.randrange(9, 23), rng.randrange(58, 399)
        d.point((x, y), fill=rng.choice(("#c79b4c", "#ad7a34", "#d0a353")))
    d.polygon(((5, 401), (26, 401), (16, 450)), fill="#b18a57")
    d.polygon(((7, 401), (16, 402), (16, 448)), fill="#e3c18d")
    d.polygon(((16, 402), (24, 401), (16, 448)), fill="#c6a06a")
    d.polygon(((13, 436), (19, 436), (16, 450)), fill="#302b28")
    d.line((15, 438, 16, 448), fill="#665b4c")
    return image


def eraser():
    image = Image.new("RGBA", (42, 150))
    d = ImageDraw.Draw(image)
    d.rounded_rectangle((2, 2, 39, 147), radius=8, fill="#654637")
    d.rounded_rectangle((4, 3, 37, 145), radius=7, fill="#c5927e")
    d.rounded_rectangle((6, 5, 33, 141), radius=6, fill="#d9b29a")
    d.line((8, 10, 8, 139), fill="#efd5b9", width=2)
    d.rectangle((3, 49, 38, 104), fill="#4a514c")
    d.rectangle((5, 50, 35, 101), fill="#6c7d70")
    d.rectangle((8, 50, 12, 101), fill="#8d9d87")
    d.line((5, 53, 35, 53), fill="#a2af94")
    d.line((4, 100, 36, 100), fill="#39433d", width=2)
    d.line((16, 68, 28, 68), fill="#d6ccac", width=2)
    d.line((16, 73, 24, 73), fill="#c4b998")
    d.line((15, 85, 28, 85), fill="#b7ba9c")
    rng = random.Random(32)
    for _ in range(90):
        x, y = rng.randrange(7, 34), rng.choice((rng.randrange(8, 47), rng.randrange(107, 141)))
        d.point((x, y), fill="#b9907d")
    return image


def cursor_pencil():
    image = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(image)
    d.polygon(((2, 29), (6, 18), (23, 1), (30, 8), (13, 25)), fill="#30271f")
    d.polygon(((7, 18), (23, 2), (29, 8), (13, 24)), fill="#bd8c3d")
    d.line((9, 18, 24, 3), fill="#efd090", width=2)
    d.polygon(((3, 28), (7, 19), (12, 24)), fill="#e3c18d")
    d.polygon(((2, 29), (4, 24), (7, 27)), fill="#292622")
    d.polygon(((24, 2), (26, 0), (31, 5), (29, 8)), fill="#ba8275")
    return image


def cursor_eraser():
    image = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(image)
    d.polygon(((3, 26), (3, 20), (20, 3), (29, 9), (29, 15), (12, 29)), fill="#544036")
    d.polygon(((4, 20), (20, 4), (28, 10), (12, 26)), fill="#dcb49d")
    d.polygon(((12, 12), (18, 6), (27, 12), (21, 18)), fill="#6c7d70")
    d.polygon(((4, 21), (12, 27), (12, 28), (4, 25)), fill="#bb8b77")
    d.line((6, 20, 12, 25), fill="#f3d9bd")
    return image


if __name__ == "__main__":
    for name, image in (
        ("pencil", pencil()), ("eraser", eraser()),
        ("pencil_cursor", cursor_pencil()), ("eraser_cursor", cursor_eraser()),
    ):
        image.save(OUT / f"research_journal_{name}.png")
