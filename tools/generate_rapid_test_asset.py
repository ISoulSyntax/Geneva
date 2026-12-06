"""Reproducible fictional rapid-test icon; no biological assay instructions."""
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1]
image = Image.new("RGBA", (16, 16))
draw = ImageDraw.Draw(image)
draw.rectangle((3, 1, 12, 14), fill="#a2afb7")
draw.rectangle((4, 2, 11, 13), fill="#e1e9e9")
draw.rectangle((5, 3, 10, 7), fill="#43565c")
draw.line((6, 4, 6, 6), fill="#d78a99")
draw.line((9, 4, 9, 6), fill="#d78a99")
draw.rectangle((6, 10, 9, 11), fill="#719bba")
image.save(root / "src/main/resources/assets/cbc_gc/textures/item/rapid_test.png")
