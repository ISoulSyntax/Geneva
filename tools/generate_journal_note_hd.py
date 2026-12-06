"""Create new high-resolution GUI assets without altering older textures."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
import random

out = Path("src/main/resources/assets/cbc_gc/textures/gui")
out.mkdir(parents=True, exist_ok=True)
book = Image.open(out / "research_journal_book.png").convert("RGBA")
book.resize((1376,704),Image.Resampling.LANCZOS).save(out / "research_journal_book_hd.png")
rng = random.Random(82614)
w, h, aa = 480, 528, 2
mask = Image.new("L", (w * aa, h * aa), 0)
draw = ImageDraw.Draw(mask)
draw.rounded_rectangle((12*aa, 7*aa, (w-12)*aa, (h-9)*aa), radius=13*aa, fill=255)
mask = mask.resize((w, h), Image.Resampling.LANCZOS)
paper = Image.new("RGBA", (w, h))
px = paper.load()
for y in range(h):
    for x in range(w):
        alpha = mask.getpixel((x,y))
        noise = rng.gauss(0, 1.45)
        edge = max(0, 1-min(x,w-1-x,y,h-1-y)/32)*3
        px[x,y] = (max(0,min(255,int(247+noise-edge))),
                   max(0,min(255,int(238+noise-edge))),
                   max(0,min(255,int(219+noise-edge))),alpha)
paper.save(out / "research_journal_note_hd.png")

shadow_alpha = mask.filter(ImageFilter.GaussianBlur(13)).point(lambda n: round(n * 0.25))
shadow = Image.new("RGBA", (w, h), (30,22,14,0))
shadow.putalpha(shadow_alpha)
shadow.save(out / "research_journal_shadow_hd.png")

for variant in range(3):
    canvas = Image.new("RGBA", (256*aa, 80*aa), (0,0,0,0))
    d = ImageDraw.Draw(canvas)
    if variant == 0:
        d.ellipse((100*aa,8*aa,155*aa,64*aa), fill=(87,48,31,230))
        d.ellipse((104*aa,6*aa,151*aa,52*aa), fill=(159,81,51,255))
        d.ellipse((110*aa,10*aa,131*aa,22*aa), fill=(229,162,121,210))
        d.line((128*aa,52*aa,125*aa,70*aa), fill=(80,66,50,220), width=4*aa)
    else:
        for x0,x1 in ([(59,197)] if variant==1 else [(14,75),(181,242)]):
            d.polygon([(x0*aa,18*aa),(x1*aa,12*aa),(x1*aa,53*aa),(x0*aa,58*aa)],
                      fill=(206,166,104,150))
            d.line((x0*aa,22*aa,x1*aa,16*aa), fill=(248,225,181,130), width=2*aa)
            d.line((x0*aa,55*aa,x1*aa,50*aa), fill=(134,100,64,90), width=2*aa)
    canvas.resize((256,80),Image.Resampling.LANCZOS).save(out / f"research_journal_fastener_{variant}.png")
