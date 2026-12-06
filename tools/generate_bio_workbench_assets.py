#!/usr/bin/env python3
"""Новая лаборатория Create, с нуля: латунь, андезит, медь, три дозирующие руки.

JSON Minecraft ограничен координатами -16..32, поэтому высокое тело разбивается
на части 16×16×16. BER размещает их в мире, предмет — уменьшенная полная сборка.
Геометрия прежнего станка здесь не используется.
"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A = ROOT / 'src/main/resources/assets/cbc_gc'
M = A / 'models/block/bio_lab'
T = A / 'textures/block'


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def png(path, pixels, size=32):
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
    raw = b''.join(b'\0' + bytes(c for p in row for c in p) for row in pixels)
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0))
                     + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


PALETTE = {'casing': (76, 87, 78), 'brass': (231, 184, 83), 'copper': (172, 89, 50),
           'steel': (117, 131, 127), 'rubber': (33, 38, 35), 'ceramic': (214, 220, 194),
           'glass': (173, 216, 210), 'white': (255, 255, 255)}
TEXTURES = {key: 'cbc_gc:block/bio_lab_' + key for key in [*PALETTE, 'biohazard']}
TEXTURES['particle'] = TEXTURES['casing']
TEXTURES['socket'] = 'cbc_gc:block/bio_lab_socket'
TEXTURES['axis'] = 'create:block/axis'
TEXTURES['axis_top'] = 'create:block/axis_top'


def biohazard_ink(x, y):
    """Геометрия общепринятого знака, не три одинаковых обруча.

    Public-domain Biohazard.svg (Wikimedia Commons): смещённые окружности
    дают заострённые серпы, отдельная дуга замыкает центральное кольцо.
    https://commons.wikimedia.org/wiki/File:Biohazard.svg
    """
    outer = hole = clip = False
    for angle in (0, 120, 240):
        a = math.radians(angle)
        px = x*math.cos(a) + y*math.sin(a)
        py = -x*math.sin(a) + y*math.cos(a)
        outer |= math.hypot(px, py+11) <= 15
        hole |= (math.hypot(px, py+15) <= 10.5
                 or (abs(px) <= 2 and -27 <= py <= -23)
                 or (abs(px) <= .5 and -6 <= py <= -2))
        clip |= math.hypot(px, py+15) <= 9.5
    radius = math.hypot(x, y)
    return (outer and not hole and radius >= 3) or (10 <= radius <= 13.5 and clip)


def textures():
    rng = random.Random(151126)
    for name, base in PALETTE.items():
        pixels = []
        for y in range(32):
            row = []
            for x in range(32):
                shade = 0 if name == 'white' else rng.randint(-5, 5)
                if name not in ('white', 'glass'):
                    if x in (0, 31) or y in (0, 31): shade -= 30
                    elif x in (1, 30) or y == 1: shade += 19
                    if name == 'casing' and y in (10, 21): shade -= 15
                    if (x, y) in ((3, 3), (28, 3), (3, 28), (28, 28)): shade += 55
                alpha = 55 if name == 'glass' else 255
                if name == 'glass' and (x in (0, 1, 30, 31) or y in (0, 1, 30, 31) or x + y in (16, 17)):
                    alpha = 170
                row.append(tuple(max(0, min(255, c + shade)) for c in base) + (alpha,))
            pixels.append(row)
        png(T / ('bio_lab_' + name + '.png'), pixels)
        if name == 'casing': casing_pixels = pixels
    # Основной цвет корпуса вместо деревянного фона gearbox; ступенчатое
    # тёмное гнездо сохраняет форму входа Create и не выглядит сквозной дырой.
    socket = []
    for y in range(32):
        row = []
        for x in range(32):
            dx, dy = abs((x+.5)/2-8), abs((y+.5)/2-8)
            radius = max(dx,dy,(dx+dy)*.7)
            color = casing_pixels[y][x]
            if radius < 4.7: color = (44,48,43,255)
            if radius < 3.7: color = (22,25,23,255)
            if radius < 2.8: color = (10,13,11,255)
            row.append(color)
        socket.append(row)
    png(T / 'bio_lab_socket.png', socket)
    # 64×64 и supersampling сохраняют тонкие кончики серпов и разрывы кольца.
    size, samples = 64, 4
    px = []
    for y in range(size):
        row = []
        for x in range(size):
            yellow = 0
            for sy in range(samples):
                for sx in range(samples):
                    vx = (x+(sx+.5)/samples)/size*602-301
                    vy = (y+(sy+.5)/samples-size/2)/size*602-82
                    triangle = vy <= 148 and abs(vx)*math.sqrt(3) <= vy+296
                    if triangle and not biohazard_ink(vx/6.5, vy/6.5): yellow += 1
            row.append(tuple(round(c*yellow/(samples*samples)) for c in (250,217,36))+(255,))
        px.append(row)
    png(T / 'bio_lab_biohazard.png', px, size)


def box(a, b, tex, **faces):
    dx, dy, dz = [b[i]-a[i] for i in range(3)]
    sizes = {'north': (dx,dy), 'south': (dx,dy), 'east': (dz,dy),
             'west': (dz,dy), 'up': (dx,dz), 'down': (dx,dz)}
    return {'from': list(a), 'to': list(b), 'faces': {
        face: {'texture': '#' + faces.get(face, tex),
               'uv': [0, 0, 16, 16] if tex == 'biohazard' else
                     [0, 0, min(16,sizes[face][0]), min(16,sizes[face][1])]}
        for face in ('north', 'south', 'east', 'west', 'up', 'down')}}


def model(name, elements, glass=False):
    data = {'textures': TEXTURES, 'elements': elements, 'ambientocclusion': False}
    if glass: data['render_type'] = 'minecraft:translucent'
    write(M / (name + '.json'), data)


def body(wide):
    r = 21 if wide else 7.7
    center_z = -8 if wide else 8
    e = []
    def b(x1,y1,z1,x2,y2,z2,t,**f):
        e.append(box((x1,y1,z1),(x2,y2,z2),t,**f))
    # Скошенный ступенчатый пьедестал в стиле корпуса механизмов Create.
    b(8-r,0,center_z-r,8+r,2,center_z+r,'rubber')
    b(8-r+.5,2,center_z-r+.5,8+r-.5,3.2,center_z+r-.5,'brass')
    b(8-r+1.2,3.2,center_z-r+1.2,8+r-1.2,12.7,center_z+r-1.2,'casing')
    b(8-r+.5,12.7,center_z-r+.5,8+r-.5,14,center_z+r-.5,'brass')
    b(8-r+1,14,center_z-r+1,8+r-1,15,center_z+r-1,'ceramic')
    # Трубопровод и медные радиаторы по бокам.
    for sign in (-1,1):
        x = 8 + sign*(r-1)
        b(x-.45,4,center_z-r+2,x+.45,12,center_z-r+3,'copper')
        for y in (4,10): b(x-.8,y,center_z-r+1.7,x+.8,y+.7,center_z-r+3.3,'brass')
        # Боковая табличка с биоопасностью — снаружи корпуса.
        x = 8 + sign*(r-1.1)
        b(x-.12,5,center_z-3,x+.12,11,center_z+3,'casing')
        # Рисунок только снаружи. На верхнем/нижнем и узких торцах — корпус.
        e[-1]['faces']['east' if sign>0 else 'west'] = {
            'texture':'#biohazard','uv':[0,0,16,16]}
    # Кольцо нагревательной площадки и опоры центральной колбы.
    b(4,15,center_z-4,12,15.8,center_z+4,'rubber')
    b(4.6,15.8,center_z-3.4,11.4,16.5,center_z+3.4,'copper')
    for x in (6.5,9): b(x,16,center_z-.8,x+.5,19,center_z+.8,'brass')
    # Вход в стиле пресса, но фон панели совпадает с нашим корпусом.
    # Квадрат оси вращается внутри гнезда; ничего не выходит за заднюю грань z=16.
    # Верх панели ниже латунной окантовки y=12.7: нет совпадающих плоскостей.
    # Сам центр оси остаётся y=8, совместимым с соседним валом Create.
    b(2,3.3,14.5,14,12.5,15.99,'casing',south='socket')
    e[-1]['faces']['south']['uv'] = [2,3.5,14,12.7]
    # Только короткие крепления. Наклонённые стойки — подвижные partial-модели BER.
    spread = 17 if wide else 5.7
    for x in (8-spread,8+spread):
        b(x-.9,14,center_z+2.3,x+.9,16,center_z+4.1,'brass')
    b(7.1,14,center_z+5.5,8.9,16,center_z+7.3,'brass')
    # Болты передней панели и латунная окантовка.
    for x in (8-r+2,8+r-2): b(x-.4,5,center_z-r+1,x+.4,11,center_z-r+1.4,'steel')
    return e


def split_body(name, elements):
    # Отдельные тайлы гарантируют валидные координаты JSON даже у широкой модели.
    tiles = {}
    for e in elements:
        lo, hi = e['from'], e['to']
        for x in range(math.floor(lo[0]/16), math.ceil(hi[0]/16)):
            for y in range(math.floor(lo[1]/16), math.ceil(hi[1]/16)):
                for z in range(math.floor(lo[2]/16), math.ceil(hi[2]/16)):
                    a = [max(lo[i], v*16)-v*16 for i,v in enumerate((x,y,z))]
                    b = [min(hi[i], (v+1)*16)-v*16 for i,v in enumerate((x,y,z))]
                    # Развёртка по размеру грани: один texel на пол-юнита модели.
                    # Не растягиваем целую квадратную текстуру на узкую полосу.
                    part = box(a,b,'casing')
                    for face, data in part['faces'].items():
                        data['texture'] = e['faces'][face]['texture']
                        if data['texture'] == '#biohazard':
                            data['uv'] = e['faces'][face]['uv']
                        elif data['texture'] == '#socket':
                            data['uv'] = e['faces'][face]['uv']
                    tiles.setdefault((x,y,z), []).append(part)
    for (x,y,z), values in tiles.items(): model(f'{name}_{x}_{y}_{z}', values)
    return list(tiles)


def main():
    M.mkdir(parents=True, exist_ok=True)
    textures()
    # Старые модели и текстуры удаляются намеренно по запросу владельца.
    old = A / 'models/block/bio_workbench'
    if old.exists():
        for p in old.glob('*.json'): p.unlink()
        old.rmdir()
    for p in T.glob('bio_workbench_*.png'): p.unlink()
    for p in M.glob('*.json'): p.unlink()
    model('beam', [box((-.35,0,-.35),(.35,16,.35),'casing'),
                   box((-.45,2,-.45),(.45,3,.45),'brass'),
                   box((-.45,13,-.45),(.45,14,.45),'brass')])
    model('joint', [box((-.8,-.8,-.8),(.8,.8,.8),'brass'),
                    box((-.5,-.5,-.95),(.5,.5,.95),'steel')])
    model('support', [box((-.6,0,-.6),(.6,16,.6),'casing'),
                      box((-.75,0,-.75),(.75,2,.75),'brass'),
                      box((-.75,14,-.75),(.75,16,.75),'brass')])
    # Начало — середина пробирки. Поперечина и запястье сзади (+Z),
    # две узкие лапки обхватывают бока, не перекрывая содержимое спереди.
    model('grip', [box((-1.1,-.3,.85),(1.1,.3,1.5),'steel'),
                   box((-1.1,-.4,-.3),(-.8,.4,1.1),'brass'),
                   box((.8,-.4,-.3),(1.1,.4,1.1),'brass')])
    cap = box((-2,-2,-1),(2,2,.05),'axis')
    for face in cap['faces'].values(): face['uv'] = [6,0,10,1.05]
    for face in ('north','south'):
        cap['faces'][face] = {'texture':'#axis_top','uv':[6,6,10,10]}
    model('shaft', [cap])
    model('liquid', [box((-.5,-.5,-.5),(.5,.5,.5),'white')])
    tiles = {}
    for wide in (False, True):
        name = 'wide' if wide else 'compact'
        e = body(wide)
        tiles[name] = split_body(name,e)
        block = 'bio_workbench_wide' if wide else 'bio_workbench'
        # Всё тело рисует BER: blockstate остаётся для частицы и предмета.
        write(A / ('models/block/' + block + '.json'), {'textures': {'particle':TEXTURES['casing']}, 'elements':[]})
        write(A / ('blockstates/' + block + '.json'), {'variants':{'facing='+f:{'model':'cbc_gc:block/'+block}
                                                                  for f in ('north','south','east','west')}})
        # В предмете станка нет фиктивных колб: реальные пробирки рисует BER из слотов.
        cz = -8 if wide else 8
        for i,x in enumerate((8-(17 if wide else 5.7),8+(17 if wide else 5.7),8)):
            # У миниатюры допустимый JSON-угол 22.5°, у BER плавный наклон около 18°.
            support = box((x-.6,16,cz+3),(x+.6,22 if i<2 else 25,cz+4.2),'casing')
            support['rotation'] = {'origin':[x,16,cz+3.6], 'axis':'z',
                                   'angle':22.5 if i==0 else -22.5 if i==1 else 0}
            e.append(support)
        scale = .30 if wide else .40
        item=[]
        for part in e:
            transformed = {k:[round((v[i]-(8 if i==0 else cz if i==2 else 18.4))*scale+8,4) for i in range(3)]
                           if k in ('from','to') else v for k,v in part.items()}
            if 'rotation' in part:
                transformed['rotation'] = dict(part['rotation'])
                transformed['rotation']['origin'] = [round((v-(8 if i==0 else cz if i==2 else 18.4))*scale+8,4)
                                                       for i,v in enumerate(part['rotation']['origin'])]
            item.append(transformed)
        write(A / ('models/item/' + block + '.json'), {'textures':TEXTURES,'elements':item,
              'display':{'gui':{'rotation':[25,225,0],'scale':[1.15,1.15,1.15]},
                         'ground':{'scale':[.5,.5,.5]},'fixed':{'scale':[.8,.8,.8]}}})
    write(A / 'models/block/bio_workbench_part.json', {'textures':{'particle':TEXTURES['casing']},'elements':[]})
    write(A / 'blockstates/bio_workbench_part.json', {'variants':{'':{'model':'cbc_gc:block/bio_workbench_part'}}})
    # Список тайлов используется рендерером: генератор не требует ручного списка.
    write(ROOT / 'tools/bio_lab_tiles.json',tiles)
    print('New laboratory assets generated:', {k:len(v) for k,v in tiles.items()})


if __name__ == '__main__': main()
