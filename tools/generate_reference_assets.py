"""Procedural textures for the fictional reference workstation and inert calibration item."""
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/textures"
for face in ("front", "side", "top", "back"):
    im = Image.new("RGBA", (16, 16), "#46565b")
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, 14, 14), fill="#a4b7ba", outline="#26373d")
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.point((x, y), fill="#43565c")
    if face == "front":
        d.rectangle((4, 3, 11, 10), fill="#263e48", outline="#687d80")
        d.rectangle((6, 4, 9, 8), fill="#6fa9b3")
        d.rectangle((4, 12, 11, 13), fill="#43565c")
    elif face == "back":
        # A unique blue-bordered shaft socket, with yellow arrows pointing at it.
        d.rectangle((3, 3, 12, 12), fill="#26373d", outline="#41c5f3")
        d.rectangle((5, 5, 10, 10), fill="#71828a", outline="#c1d9e3")
        d.rectangle((7, 7, 8, 8), fill="#172832")
        d.polygon(((0, 6), (2, 8), (0, 10)), fill="#f3cb52")
        d.polygon(((15, 6), (13, 8), (15, 10)), fill="#f3cb52")
        d.polygon(((6, 0), (8, 2), (10, 0)), fill="#f3cb52")
        d.polygon(((6, 15), (8, 13), (10, 15)), fill="#f3cb52")
    elif face == "side":
        for y in (5, 7, 9):
            d.line((4, y, 11, y), fill="#43565c")
    else:
        d.rectangle((4, 4, 11, 11), fill="#566d75", outline="#26373d")
    (root / "block").mkdir(parents=True, exist_ok=True)
    im.save(root / f"block/reference_station_{face}.png")
im = Image.new("RGBA", (16, 16))
d = ImageDraw.Draw(im)
d.rectangle((5, 1, 10, 3), fill="#657d86")
d.rectangle((6, 4, 9, 12), fill="#90b5c3", outline="#d4e7e9")
d.line((7, 13, 8, 13), fill="#d4e7e9")
d.rectangle((7, 9, 8, 12), fill="#7b9baf")
d.rectangle((6, 5, 9, 7), fill="#e1e9e9")
im.save(root / "item/safe_reference.png")
