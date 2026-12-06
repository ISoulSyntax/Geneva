"""Original procedural 32px blood decal; deterministic, transparent, no external artwork."""
from pathlib import Path
import random
from PIL import Image, ImageDraw

rng = random.Random(224745)
image = Image.new("RGBA", (32, 32))
draw = ImageDraw.Draw(image)
for _ in range(34):
    x, y = rng.gauss(16, 5), rng.gauss(16, 4)
    radius = rng.uniform(1, 4)
    draw.ellipse((x-radius, y-radius, x+radius, y+radius),
                 fill=(rng.randrange(90, 130), rng.randrange(5, 16), rng.randrange(7, 20), rng.randrange(180, 245)))
for _ in range(16):
    x, y = rng.randrange(2, 30), rng.randrange(2, 30)
    draw.rectangle((x, y, x+1, y+1), fill=(110, 8, 12, 180))
output = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/textures/misc/blood_stain.png"
output.parent.mkdir(parents=True, exist_ok=True)
image.save(output)
print(output)
