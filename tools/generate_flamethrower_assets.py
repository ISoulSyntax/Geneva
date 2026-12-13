#!/usr/bin/env python3
"""Оригинальная 3D-модель, 4 набора огненных спрайтов и синтезированные звуки.
Для Ogg: numpy + soundfile; ни чужие модели, ни готовые/ванильные звуки не используются.
"""
import argparse
import json
import math
import random
import struct
import sys
import zlib
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'src/main/resources/assets/cbc_gc'


def write(path,data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')


def png(path,pixels):
    def chunk(kind,data):
        return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)
    size=len(pixels)
    raw=b''.join(b'\0'+bytes(c for p in row for c in p) for row in pixels)
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',size,size,8,6,0,0,0))
                    +chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))


def assets(body_only=False):
    rng=random.Random(240915)
    palette={'steel':(87,95,61),'edge':(129,134,115),'copper':(186,126,60),
             'paint':(164,57,33),'rubber':(34,31,34),'red':(211,72,36),'hot':(255,171,46),
             'barrel':(53,54,58),'needle':(255,255,255)}
    for name,color in palette.items():
        px=[]
        for y in range(32):
            row=[]
            for x in range(32):
                shade=rng.choice((-7,-3,0,0,0,3,7))
                if name=='rubber': shade+=(-12,10,0,0)[y%4]
                elif name in ('steel','paint','barrel','edge','copper'):
                    shade+=(18,6,0,-6,-12,0,0,5)[y%8]
                    if (x+y*3)%23==0:shade+=24
                row.append(tuple(max(0,min(255,c+shade)) for c in color)+(255,) if name!='needle' else (*color,255))
            px.append(row)
        if name=='steel':
            # Faded enamel side panel. Its 28x8 crop maps to both long sides.
            for y in range(8):
                for x in range(28):
                    if y in (0,7) or x in (0,27): c=(42,43,38)
                    elif x in (1,26) or y==1:c=(153,153,100)
                    elif x in (3,5,7,9) and 2<=y<=5:c=(38,38,35)
                    elif x in (13,14,16,19,20,21) and y in (3,4):c=(210,201,156)
                    elif x in (23,24):c=(217,148,55)
                    else:continue
                    px[y+4][x+4]=(*c,255)
        if name=='paint':
            for y,c in ((6,(82,40,29)),(7,(252,190,75)),(8,(212,134,40)),(9,(86,41,28)),(14,(91,37,29))):
                for x in range(32):
                    if x%13!=0:px[y][x]=(*c,255)
        if body_only and name=='needle':continue
        png(A/f'textures/item/flamethrower_{name}.png',px)
    gauge=[]
    for y in range(64):
        row=[]
        for x in range(64):
            col=(190,198,180)
            if min(x,y,63-x,63-y)<2 or y in (32,33): col=(42,52,48)
            for index,cy in enumerate((24,54)):
                dx,dy=x-31.5,y-cy
                radius=math.hypot(dx,dy)
                angle=math.degrees(math.atan2(-dy,dx))
                if 14<=radius<=18 and 25<=angle<=155:
                    value=(155-angle)/130
                    if index==1: value=1-value
                    col=(173,69,48) if value<.28 else (175,158,81) if value<.62 else (94,138,77)
                if 11<=radius<=19 and 25<=angle<=155 and abs(angle-round(angle/20)*20)<2:
                    col=(40,49,43)
            row.append(col+(255,))
        gauge.append(row)
    glyphs={'F':['111','100','110','100','100'],'U':['101','101','101','101','111'],
            'E':['111','100','110','100','111'],'L':['100','100','100','100','111'],
            'H':['101','101','111','101','101'],'A':['010','101','111','101','101'],
            'T':['111','010','010','010','010']}
    for text,top in (('FUEL',3),('HEAT',34)):
        for i,char in enumerate(text):
            for yy,line in enumerate(glyphs[char]):
                for xx,pixel in enumerate(line):
                    if pixel=='1': gauge[top+yy][24+i*4+xx]=(37,47,42,255)
    if not body_only:png(A/'textures/item/flamethrower_gauge.png',gauge)
    elements=[]
    def box(a,b,tex,faces=None):
        size=[b[i]-a[i] for i in range(3)]
        dims={'north':(size[0],size[1]),'south':(size[0],size[1]),'west':(size[2],size[1]),
              'east':(size[2],size[1]),'up':(size[0],size[2]),'down':(size[0],size[2])}
        e={'from':list(a),'to':list(b),'faces':{f:{'texture':'#'+tex,'uv':[2,2,2+min(14,d[0]),2+min(14,d[1])]} for f,d in dims.items()}}
        if faces:
            for face,t in faces.items(): e['faces'][face]={'texture':'#'+t,'uv':[0,0,16,16]}
        elements.append(e)
        return e
    def cylinder_y(cx,cz,bottom,top,radius,tex):
        # Восьмигранный баллон: центральный крест + четыре диагональные грани.
        a=radius*(math.sqrt(2)-1)
        box((cx-a,bottom,cz-radius),(cx+a,top,cz+radius),tex)
        box((cx-radius,bottom,cz-a),(cx+radius,top,cz+a),tex)
        for sx,sz in ((1,1),(1,-1),(-1,1),(-1,-1)):
            center=(cx+sx*radius/2,(bottom+top)/2,cz+sz*radius/2)
            hx=(radius-a)/math.sqrt(2); hz=a/math.sqrt(2)
            if sx!=sz: hx,hz=hz,hx
            e=box((center[0]-hx,bottom,center[2]-hz),(center[0]+hx,top,center[2]+hz),tex)
            e['rotation']={'origin':list(center),'axis':'y','angle':45}

    # Узкий металлический ресивер и длинный двухтрубный ствол по референсу.
    box((6,8,2),(10,11.9,15.7),'steel')
    box((5.75,11.65,2),(10.25,12.15,15.8),'edge')
    box((6.4,7.7,2),(9.6,8.2,15.8),'barrel')
    box((6.45,9.3,-13.8),(7.55,10.8,3),'barrel')
    box((8.45,9.3,-13.8),(9.55,10.8,3),'barrel')
    box((7.65,8.5,-14),(8.35,9.2,3),'edge')
    # Хомуты не заполняют промежуток между трубками.
    for z,band in ((-8.8,'copper'),(-3.8,'edge'),(.6,'copper')):
        box((6.1,8.8,z),(6.6,11.3,z+.45),band)
        box((9.4,8.8,z),(9.9,11.3,z+.45),band)
        box((6.1,10.9,z),(9.9,11.4,z+.45),band)
        box((6.1,8.6,z),(9.9,9.05,z+.45),band)
    # Перфорированный кожух: реальные просветы, а не чёрные нарисованные точки.
    for x in (5.9,9.65):
        for y in (8.5,11.45): box((x,y,-15.6),(x+.45,y+.4,-10.2),'edge')
        for z in (-15.6,-14,-12.2,-10.6): box((x,8.5,z),(x+.45,11.85,z+.4),'steel')
    for z in (-15.7,-10.5):
        box((5.9,8.5,z),(10.1,8.95,z+.4),'edge')
        box((5.9,11.4,z),(10.1,11.85,z+.4),'edge')
    # Две небольшие верхние форсунки и запальник.
    for x in (5.5,9.6):
        box((x,11.8,-15.4),(x+.9,12.65,-11.6),'barrel')
        for z in (-15.5,-12): box((x-.1,11.7,z),(x+1,12.75,z+.4),'edge')
    box((7.7,7.9,-15.8),(8.3,8.6,-10),'barrel')
    box((7.65,7.85,-15.9),(8.35,8.65,-15.4),'hot')
    # Один нижний металлический баллон, без прежних двух задних коробок.
    cylinder_y(8,5.8,.5,7,1.9,'paint')
    cylinder_y(8,5.8,7,7.7,1.35,'edge')
    cylinder_y(8,5.8,7.7,8.3,.75,'copper')
    for y in (1.1,5.8): cylinder_y(8,5.8,y,y+.35,1.98,'edge')
    box((7.5,7.8,4.2),(8.5,8.4,6.5),'copper')
    # Рукоятка и замкнутая скоба; спуск вынесен внутрь и выделен красным.
    box((6.85,1.7,12.6),(9.15,8.2,14.7),'rubber')
    box((6.55,1.3,12.3),(9.45,1.95,15),'edge')
    box((7.1,2.5,9.2),(8.9,3,12.7),'edge')
    box((7.1,2.5,9.2),(8.9,7.8,9.7),'steel')
    box((7.65,4.2,11.3),(8.35,7.6,11.9),'red')
    box((7.2,8,15.7),(8.8,10.8,17),'barrel')
    # Петля шланга в плоскости рукоятки, с угловыми сегментами под 45°.
    box((7.65,7,18.5),(8.35,9,19.2),'rubber')
    box((7.65,2,19.1),(8.35,7.2,19.8),'rubber')
    box((7.65,.5,13.7),(8.35,1.2,17.2),'rubber')
    for cy,cz,angle in ((8.8,17.8,45),(1.7,18.3,-45),(1.7,12.8,45)):
        e=box((7.65,cy-1.15,cz-.35),(8.35,cy+1.15,cz+.35),'rubber')
        e['rotation']={'origin':[8,cy,cz],'axis':'x','angle':angle}
    for z in (16.6,18): box((7.4,8.1,z),(8.6,9.4,z+.5),'copper')
    for z in (3,8,13.7):
        for x in (5.85,9.9): box((x,9,z),(x+.25,9.65,z+.65),'edge')
    # Наклонный прибор с двумя шкалами. Стрелки и числа рисуются живым ItemRenderer.
    for a,b,tex in [((5.35,11.8,9.05),(10.65,17.1,9.45),'steel'),
                    ((5.55,12,9.45),(10.45,16.95,9.68),'edge'),
                    ((5.75,12.15,9.69),(10.25,16.85,9.72),'barrel')]:
        e=box(a,b,tex,{'south':'gauge'} if tex=='barrel' else None)
        e['rotation']={'origin':[8,11.8,9.5],'axis':'x','angle':-45}
    textures={key:'cbc_gc:item/flamethrower_'+key for key in (*palette,'gauge')}
    textures['particle']=textures['steel']
    write(A/'models/item/flamethrower_body.json',{'textures':textures,'elements':elements,'ambientocclusion':False})
    if body_only:return
    needle=box((-.055,-.12,-.015),(.055,1.12,.015),'needle')
    pivot=box((-.10,-.10,-.025),(.10,.10,.025),'needle')
    write(A/'models/item/flamethrower_needle.json',{'textures':textures,'elements':[needle,pivot],'ambientocclusion':False})
    write(A/'models/item/flamethrower.json',{'parent':'builtin/entity','textures':{'particle':textures['particle']},'gui_light':'front',
          'display':{'gui':{'rotation':[24,135,0],'translation':[0,0,0],'scale':[.54,.54,.54]},
                     'firstperson_righthand':{'rotation':[0,0,0],'translation':[-4.8,2.5,1.5],'scale':[.65,.65,.65]},
                     'firstperson_lefthand':{'rotation':[0,0,0],'translation':[-4.8,2.5,1.5],'scale':[.65,.65,.65]},
                     'thirdperson_righthand':{'rotation':[0,0,0],'translation':[0,2,1],'scale':[.7,.7,.7]},
                     'thirdperson_lefthand':{'rotation':[0,0,0],'translation':[0,2,1],'scale':[.7,.7,.7]},
                     'ground':{'rotation':[0,0,90],'translation':[0,3,0],'scale':[.45,.45,.45]},
                     'fixed':{'rotation':[0,90,0],'scale':[.6,.6,.6]}}})
    for kind in ('core','wisp','smoke','ember'):
        textures=[]
        for frame in range(4):
            pixels=[]
            for y in range(32):
                row=[]
                for x in range(32):
                    px=(x-15.5)/15.5; py=(y-15.5)/15.5
                    angle=math.atan2(py,px); radius=math.hypot(px,py)
                    edge=.78+.12*math.sin(angle*5+frame*1.7)+.06*math.sin(angle*9-frame)
                    if kind=='ember': edge=.23
                    if kind=='smoke': edge=.8+.1*math.sin(angle*6+frame)
                    alpha=max(0,min(1,(edge-radius)*5))
                    if kind in ('wisp','core'): alpha*=.7+.3*math.sin(x*.8+y*.45+frame)**2
                    color=(255,255,255)
                    if kind=='smoke':
                        shade=int(170+55*math.sin(x*.4+y*.3+frame)**2)
                        color=(shade,shade,shade)
                    row.append(color+(int(alpha*255),))
                pixels.append(row)
            name=f'flamethrower_{kind}_{frame}'
            png(A/f'textures/particle/{name}.png',pixels)
            textures.append('cbc_gc:'+name)
        write(A/f'particles/fire_{kind}.json',{'textures':textures})
    write(ROOT/'src/main/resources/data/cbc_gc/recipe/flamethrower.json',{
        'type':'minecraft:crafting_shaped','category':'equipment','pattern':['PPP','IMT','HCH'],
        'key':{'P':{'item':'create:fluid_pipe'},'I':{'item':'minecraft:iron_ingot'},
               'M':{'item':'create:precision_mechanism'},'T':{'item':'create:fluid_tank'},
               'H':{'item':'cbc_gc:aluminum_hose'},'C':{'item':'minecraft:copper_ingot'}},
        'result':{'id':'cbc_gc:flamethrower','count':1}})
    print('Generated reference-style iron flamethrower:',len(elements)-2,'body elements, live instrument screen, 16 particle sprites, recipe')


def audio(deps):
    if deps: sys.path.insert(0,str(deps))
    import numpy as np
    import soundfile as sf
    target=A/'sounds'; target.mkdir(exist_ok=True)
    sounds=json.loads((A/'sounds.json').read_text(encoding='utf-8'))
    rate=44100
    durations={'valve':.35,'ignite':.65,'roar':3,'stop':.65,'empty':.25,'overheat':1.3,'reload':1.1,'impact':.5}
    for index,(name,duration) in enumerate(durations.items()):
        clips=[]
        for variant in range(3 if name in ('ignite','impact') else 2 if name in ('valve','reload') else 1):
            rng=np.random.default_rng(8112026+index*41+variant)
            t=np.arange(int(rate*duration))/rate
            white=rng.standard_normal(len(t))
            frequencies=np.fft.rfftfreq(len(t),1/rate)
            # Собственная турбулентность: спектрально окрашенный шум + низкий привод.
            colored=np.fft.irfft(np.fft.rfft(white)/np.maximum(1,frequencies/95)**.66,n=len(t))
            colored/=max(np.std(colored),.001)
            if name=='roar':
                # Низкий широкополосный рёв, а не высокочастотное шипение.
                # Присланные записи служат только ориентиром по тембру:
                # их аудиоданные не используются в синтезе и не включаются в мод.
                spectrum=np.fft.rfft(white)
                highpass=frequencies/np.maximum(frequencies+22,1)
                body=np.fft.irfft(spectrum*highpass/np.sqrt(1+(frequencies/420)**4),n=len(t))
                bass=np.fft.irfft(spectrum*highpass*np.exp(-.5*(frequencies/125)**2),n=len(t))
                body/=max(np.std(body),.001)
                bass/=max(np.std(bass),.001)
                turbulence=.84+.10*np.sin(t*29)**2+.06*np.sin(t*73+.4*np.sin(t*7))
                signal=(.25*body+.10*bass+.025*np.sin(2*np.pi*53*t+.2*np.sin(t*11)))*turbulence
            elif name=='ignite':
                signal=.37*colored*np.exp(-t*5)+.32*np.sin(2*np.pi*(75*t+45*t*t))*np.exp(-t*9)
                signal+=.1*(white-np.roll(white,1))*np.exp(-t*75)
            elif name=='stop': signal=.2*colored*np.exp(-t*6)+.08*np.sin(2*np.pi*380*t)*np.exp(-np.maximum(t-.17,0)*28)*(t>.17)
            elif name=='overheat': signal=.16*colored*np.exp(-t*2.6)+.13*np.sin(2*np.pi*910*t)*np.exp(-t*5)
            elif name=='reload':
                signal=.08*colored*np.sin(np.pi*t/duration)**2
                for onset in (0,.25,.71):
                    u=np.maximum(t-onset,0)
                    signal+=(t>=onset)*(.17*np.sin(2*np.pi*240*u)+.13*white)*np.exp(-u*38)
            elif name=='impact': signal=.3*colored*np.exp(-t*10)+.1*np.sin(2*np.pi*63*t)*np.exp(-t*12)
            else: signal=(.22*white+.15*np.sin(2*np.pi*630*t))*np.exp(-t*(22 if name=='valve' else 45))
            signal=np.tanh(signal*1.5)
            if name=='roar':
                # Убираем свистящие гармоники, возникающие после компрессии.
                signal=np.fft.irfft(np.fft.rfft(signal)/np.sqrt(1+(frequencies/950)**6),n=len(t))
            signal*=np.minimum(t/.004,1)*np.minimum((duration-t)/.015,1)
            signal*=.78/max(np.max(np.abs(signal)),.001)
            filename=f'flamethrower_{name}_{variant}'
            sf.write(target/(filename+'.ogg'),signal,rate,format='OGG',subtype='VORBIS')
            clips.append({'name':'cbc_gc:'+filename})
        sounds['flamethrower_'+name]={'sounds':clips}
    write(A/'sounds.json',sounds)
    print('Generated 8 original sound events / 14 mono Vorbis clips from oscillators and noise')


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--deps-path',type=Path)
    parser.add_argument('--skip-audio',action='store_true')
    args=parser.parse_args()
    assets()
    if not args.skip_audio: audio(args.deps_path)
