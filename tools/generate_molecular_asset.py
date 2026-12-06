"""Distinct panel for a fictional in-game quantitative analyzer."""
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/textures/block"
image = Image.new("RGBA", (16, 16), "#46565b")
draw = ImageDraw.Draw(image)
draw.rectangle((1, 1, 14, 14), fill="#a4b7ba", outline="#26373d")
draw.rectangle((3, 3, 12, 11), fill="#1e303e", outline="#667b91")
for x, height in ((5, 2), (7, 4), (9, 6), (11, 3)):
    draw.line((x, 10, x, 10-height), fill="#72cee1")
draw.rectangle((4, 13, 11, 13), fill="#697cc1")
image.save(root / "molecular_analyzer_front.png")
