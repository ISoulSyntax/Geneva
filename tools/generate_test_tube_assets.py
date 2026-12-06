#!/usr/bin/env python3
"""Ванильный 16×16 спрайт пробирки: ось под 45°, отдельная маска жидкости.
Без Pillow: PNG RGBA8 записывается стандартной библиотекой Python.
"""
import json
import math
import struct
import zlib
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/cbc_gc'


def png(path,pixels):
    def chunk(kind,data):
        return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)
    raw=b''.join(b'\0'+bytes(c for px in row for c in px) for row in pixels)
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,6,0,0,0))
                     +chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))


def main():
    glass=[]; liquid=[]
    for y in range(16):
        grow=[]; lrow=[]
        for x in range(16):
            # Горлышко сверху справа, закруглённое дно снизу слева.
            t=((x+.5)-8-((y+.5)-8))/math.sqrt(2)
            s=((x+.5)-8+((y+.5)-8))/math.sqrt(2)
            width=1.8 if t<=4.5 else 2.4
            inside=(-6.8<=t<=6.7 and abs(s)<=width
                    and (t>=-5.1 or (t+5.1)**2+s*s<=1.8**2))
            g=(0,0,0,0); l=(0,0,0,0)
            if inside:
                # Замыкаем дно: два соседа крайнего нижнего левого пикселя
                # тоже должны быть стеклом, а не прозрачным внутренним слоем.
                rim=t>5.0 or abs(s)>1.1 or t<-5.5
                if rim:
                    g=(201,229,228,255) if s<0 else (83,118,136,255)
                    if t>6.1: g=(123,159,167,255)
                # Внутри почти чистое стекло, без молочно-белой полосы поверх
                # содержимого: при cutout-рендере она полностью скрывала жидкость.
                elif s<-.35: g=(233,249,246,24)
                else: g=(159,202,208,8)
                if -5.65<=t<=2.8 and abs(s)<1.1:
                    shade=255 if s<0 else 205
                    if t>2.0: shade=255
                    l=(shade,shade,shade,255)
            grow.append(g); lrow.append(l)
        glass.append(grow); liquid.append(lrow)
    png(ASSETS/'textures/item/test_tube.png',glass)
    png(ASSETS/'textures/item/test_tube_liquid.png',liquid)
    models=ASSETS/'models/item'
    (models/'test_tube.json').write_text(json.dumps({
        'parent':'minecraft:item/generated','textures':{'layer0':'cbc_gc:item/test_tube'},
        'overrides':[{'predicate':{'cbc_gc:filled':1},'model':'cbc_gc:item/test_tube_filled'}]},indent=2)+'\n',encoding='utf-8')
    (models/'test_tube_filled.json').write_text(json.dumps({
        'parent':'minecraft:item/generated','textures':{'layer0':'cbc_gc:item/test_tube_liquid',
                                                      'layer1':'cbc_gc:item/test_tube'}},indent=2)+'\n',encoding='utf-8')
    print('Generated test tube: 16x16 diagonal glass + tinted contents mask')


if __name__=='__main__': main()
