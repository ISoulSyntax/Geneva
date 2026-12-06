"""Generate neutral GUI-only demo sprites; does not alter item textures."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

out=Path("src/main/resources/assets/cbc_gc/textures/gui")
size=128
points=[(34,10),(94,10),(118,34),(118,94),(94,118),(34,118),(10,94),(10,34)]
mask=Image.new("L",(size,size),0)
ImageDraw.Draw(mask).polygon(points,fill=255)
shadow=Image.new("RGBA",(size,size),(53,36,27,0))
shadow.putalpha(mask.filter(ImageFilter.GaussianBlur(5)).point(lambda a:round(a*.22)))
shadow.save(out/"ui_demo_token_shadow.png")
image=Image.new("RGBA",(size,size),(0,0,0,0))
d=ImageDraw.Draw(image)
d.polygon(points,fill=(46,27,34,255))
d.polygon([(37,14),(91,14),(114,37),(114,91),(91,114),(37,114),(14,91),(14,37)],fill=(116,38,48,255))
d.polygon([(40,21),(88,21),(107,40),(107,88),(88,107),(40,107),(21,88),(21,40)],fill=(81,25,35,255))
d.line([(40,21),(88,21),(107,40)],fill=(180,95,104,255),width=2)
image.save(out/"ui_demo_token.png")
