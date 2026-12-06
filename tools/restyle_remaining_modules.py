"""Restyle only module icons without a matching user-supplied root PNG.

The new canvas is inferred from the supplied examples. Existing pictograms are
recoloured, not redrawn with changes to module mechanics or item definitions.
"""
from collections import Counter
from pathlib import Path
from PIL import Image

root=Path(__file__).resolve().parent.parent
items=root/"src/main/resources/assets/cbc_gc/textures/item"
references=sorted(p for p in root.glob("*.png") if (items/("module_"+p.name)).exists())
examples=[Image.open(p).convert("RGBA") for p in references]
if len(examples)<3 or any(image.size!=(32,32) for image in examples):
    raise SystemExit("Expected the existing 32x32 reference icons.")

transparent=(0,0,0,0)
background=(95,18,18,255)
edge=(146,28,28,255)
black=(0,0,0,255)
canvas=Image.new("RGBA",(32,32),transparent)
for y in range(32):
    for x in range(32):
        counts=Counter(image.getpixel((x,y)) for image in examples)
        if counts[transparent]>=len(examples)//2:
            pixel=transparent
        elif counts[black]>=len(examples)*3//4:
            pixel=black
        elif counts[edge]>=len(examples)//2:
            pixel=edge
        else:
            pixel=background
        canvas.putpixel((x,y),pixel)

for target in sorted(items.glob("module_*.png")):
    if (root/target.name.removeprefix("module_")).exists():
        continue
    source=Image.open(target).convert("RGBA")
    if source.size!=(32,32):
        raise SystemExit(f"Unexpected icon size: {target}")
    if not any(pixel[:3]==(37,23,32) for pixel in source.getdata()):
        print(f"Skipping already restyled: {target.name}")
        continue
    result=canvas.copy()
    glyph={}
    for y in range(7,26):
        for x in range(6,26):
            r,g,b,a=source.getpixel((x,y))
            if a<128 or (r,g,b) in ((37,23,32),(45,13,25),(199,43,59)):
                continue
            # Trim the former red hexagonal bezel; pale/cyan/green colours are
            # pictogram strokes. Bright red is kept only in the inner area.
            if (r,g,b)==(240,74,85) and not (9<=x<=22 and 10<=y<=22):
                continue
            if r>=225 and g>=180 and b>=170:
                color=(255,255,255,255)
            elif r>190 and g<120 and b<130:
                color=(255,0,0,255)
            elif target.name=="module_water_transmission.png":
                color=(255,255,255,255)
            else:
                color=(255,214,66,255)
            if canvas.getpixel((x,y))==background:
                glyph[x,y]=color
    for (x,y),color in glyph.items():
        result.putpixel((x,y),color)
    result.save(target)
    print(target.name)
