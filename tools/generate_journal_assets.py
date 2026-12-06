"""Generate original parchment GUI art; no source textures are modified."""
from PIL import Image, ImageDraw, ImageFilter
import random
from pathlib import Path

OUT = Path("src/main/resources/assets/cbc_gc/textures/gui")
OUT.mkdir(parents=True, exist_ok=True)
rng = random.Random(1968)
w, h = 688, 352
img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle((4, 6, w-4, h-4), 12, fill=(47, 37, 31, 255), outline=(25, 20, 17, 255), width=4)
d.rounded_rectangle((13, 13, w-13, h-14), 8, fill=(141, 92, 55, 255))
d.rounded_rectangle((20, 14, w//2-1, h-19), 6, fill=(210, 174, 124, 255))
d.rounded_rectangle((w//2+1, 14, w-20, h-19), 6, fill=(214, 179, 130, 255))
pixels = img.load()
for y in range(18, h-20):
    for x in range(23, w-22):
        if x in range(w//2-3, w//2+4):
            continue
        edge = min(x-23, w-23-x, y-18, h-21-y)
        seam = abs(x-w//2)
        shade = max(0, 17-edge)*.7 + max(0, 22-seam)*.38
        noise = rng.gauss(0, 2.0)
        r,g,b,a = pixels[x,y]
        pixels[x,y] = (int(max(0,min(255,r-shade+noise))), int(max(0,min(255,g-shade+noise))),
                       int(max(0,min(255,b-shade+noise))), a)
d.line((w//2, 17, w//2, h-20), fill=(107, 70, 42, 255), width=3)
img.save(OUT / "research_journal_book.png")

note = Image.new("RGBA", (224, 172), (0,0,0,0))
d = ImageDraw.Draw(note)
d.polygon([(9,8),(218,11),(215,163),(14,159)], fill=(246,235,211,255), outline=(160,143,117,255), width=2)
for y in range(37, 152, 22):
    d.line((25,y,204,y+2), fill=(188,180,164,150), width=1)
d.polygon([(85,3),(145,4),(144,20),(84,19)], fill=(203,155,89,190))
note.save(OUT / "research_journal_note.png")
