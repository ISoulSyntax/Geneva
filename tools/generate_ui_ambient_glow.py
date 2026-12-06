"""Create a reusable straight-alpha, softly feathered ambient glow."""
from pathlib import Path
from PIL import Image
import math

size=256
image=Image.new("RGBA",(size,size),(255,255,255,0))
pixels=image.load()
for y in range(size):
    for x in range(size):
        dx=(x+.5-size/2)/(size/2)
        dy=(y+.5-size/2)/(size/2)
        radius=math.hypot(dx,dy)
        alpha=round(92*math.exp(-4.5*radius*radius)*max(0,1-radius)**2)
        pixels[x,y]=(255,255,255,alpha)
image.save(Path("src/main/resources/assets/cbc_gc/textures/gui/ui_ambient_glow.png"))
