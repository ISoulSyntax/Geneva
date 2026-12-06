"""Prepare straight-alpha contact shadows from the original paper mask."""
from pathlib import Path
from PIL import Image, ImageFilter

out=Path("src/main/resources/assets/cbc_gc/textures/gui")
mask=Image.open(out / "research_journal_note_hd.png").convert("RGBA").getchannel("A")
for name,radius,opacity in (("research_journal_shadow_hd.png",6,51),
                            ("research_journal_shadow_lift_hd.png",14,80)):
    alpha=mask.filter(ImageFilter.GaussianBlur(radius)).point(lambda value:round(value*opacity/255))
    # Fade to transparent at the texture boundary rather than clipping a blur.
    pixels=alpha.load()
    for y in range(alpha.height):
        for x in range(alpha.width):
            edge=min(x,y,alpha.width-1-x,alpha.height-1-y)
            if edge<16:
                pixels[x,y]=round(pixels[x,y]*edge/16)
    image=Image.new("RGBA",mask.size,(0x49,0x35,0x22,0))
    image.putalpha(alpha)
    image.save(out / name)
