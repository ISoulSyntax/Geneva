"""Original 32px pixel icons. Standard library only; rerun from the project root."""
from pathlib import Path
import json
import math
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/cbc_gc'
TEXTURES = ASSETS / 'textures/item'
MODELS = ASSETS / 'models/item'
MODULES = ['air_transmission', 'contact_transmission', 'object_transmission',
           'uv_resistance', 'antiseptic_resistance', 'drying_resistance',
           'immune_masking', 'glycan_shield', 'rapid_onset', 'persistence',
           'cough', 'fever', 'fatigue', 'nausea', 'bleeding', 'blindness', 'blood_transmission', 'water_transmission',
           'dizziness', 'headache', 'chills', 'tinnitus', 'appetite_loss', 'vomiting', 'muscle_weakness',
           'convulsions', 'coordination_loss', 'photophobia', 'confusion', 'paralysis', 'unconsciousness',
           'respiratory_distress', 'organ_failure', 'neurological_syndrome', 'critical_exhaustion',
           'climate_adaptation', 'water_resistance', 'fire_resistance',
           'filtration_resistance', 'symptom_masking', 'latency', 'false_signature', 'slow_progression',
           'dormancy', 'cyclic_activity', 'instability', 'genome_stability', 'livestock_transmission']


class Canvas:
    def __init__(self, size=32):
        self.size = size
        self.pixels = [(0, 0, 0, 0)] * (size * size)

    def dot(self, x, y, color):
        x, y = int(x), int(y)
        if 0 <= x < self.size and 0 <= y < self.size:
            self.pixels[y * self.size + x] = (*color[:3], color[3] if len(color) > 3 else 255)

    def rect(self, x, y, w, h, color):
        for yy in range(y, y+h):
            for xx in range(x, x+w):
                self.dot(xx, yy, color)

    def line(self, a, b, color, width=1):
        dx, dy = b[0]-a[0], b[1]-a[1]
        steps = max(abs(dx), abs(dy), 1)
        for i in range(steps+1):
            self.rect(round(a[0]+dx*i/steps), round(a[1]+dy*i/steps), width, width, color)

    def poly(self, points, color):
        for y in range(self.size):
            crosses = []
            for a, b in zip(points, points[1:]+points[:1]):
                if min(a[1], b[1]) <= y < max(a[1], b[1]):
                    crosses.append(a[0]+(y-a[1])*(b[0]-a[0])/(b[1]-a[1]))
            crosses.sort()
            for x0, x1 in zip(crosses[::2], crosses[1::2]):
                for x in range(math.ceil(x0), math.floor(x1)+1):
                    self.dot(x, y, color)

    def ring(self, x, y, r, color):
        for step in range(64):
            a = step*math.tau/64
            self.dot(round(x+math.cos(a)*r), round(y+math.sin(a)*r), color)

    def save(self, path):
        def chunk(kind, data):
            return struct.pack('>I', len(data))+kind+data+struct.pack('>I', zlib.crc32(kind+data))
        raw = b''.join(b'\0'+bytes(v for p in self.pixels[y*self.size:(y+1)*self.size] for v in p)
                       for y in range(self.size))
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR', struct.pack('>IIBBBBB', self.size, self.size, 8, 6, 0, 0, 0))
                         +chunk(b'IDAT', zlib.compress(raw))+chunk(b'IEND', b''))


def module_icon(name):
    c = Canvas()
    c.poly([(16, 1), (29, 8), (29, 23), (16, 30), (3, 23), (3, 8)], (45, 13, 25))
    c.poly([(16, 3), (27, 9), (27, 22), (16, 28), (5, 22), (5, 9)], (199, 43, 59))
    c.poly([(16, 5), (25, 10), (25, 21), (16, 26), (7, 21), (7, 10)], (37, 23, 32))
    ink = (242, 217, 219)
    accent = (240, 74, 85)
    if name == 'air_transmission':
        for y, end in [(11, 21), (16, 23), (21, 19)]:
            c.line((9, y), (end, y), ink, 2)
            c.line((end-2, y-2), (end+1, y), ink)
    elif name == 'contact_transmission':
        c.rect(9, 14, 5, 7, ink); c.rect(18, 14, 5, 7, ink)
        c.line((13, 12), (18, 17), ink, 2); c.line((13, 17), (18, 12), ink, 2)
        c.rect(14, 18, 4, 3, accent)
    elif name == 'livestock_transmission':
        c.poly([(11, 12), (21, 12), (22, 20), (19, 24), (13, 24), (10, 20)], ink)
        c.line((11, 14), (8, 9), ink, 2); c.line((21, 14), (24, 9), ink, 2)
        c.rect(12, 16, 2, 2, (55, 30, 41)); c.rect(18, 16, 2, 2, (55, 30, 41))
        c.rect(13, 20, 7, 3, accent)
        c.line((11, 8), (21, 8), accent); c.poly([(21, 6), (24, 8), (21, 10)], accent)
    elif name == 'object_transmission':
        c.poly([(10, 10), (19, 10), (22, 13), (22, 22), (10, 22)], ink)
        c.rect(12, 12, 7, 8, (55, 30, 41)); c.ring(18, 18, 3, accent)
    elif name == 'uv_resistance':
        c.ring(16, 15, 4, ink)
        for a in range(8):
            dx, dy = math.cos(a*math.pi/4), math.sin(a*math.pi/4)
            c.line((round(16+dx*6), round(15+dy*6)), (round(16+dx*8), round(15+dy*8)), accent)
    elif name == 'antiseptic_resistance':
        c.rect(12, 10, 9, 12, ink); c.rect(14, 8, 5, 2, accent)
        c.rect(15, 13, 3, 7, accent); c.rect(13, 15, 7, 3, accent)
    elif name in ('drying_resistance', 'bleeding', 'blood_transmission', 'water_transmission'):
        liquid = (83, 177, 235) if name == 'water_transmission' else accent if name in ('bleeding', 'blood_transmission') else ink
        c.poly([(16, 8), (22, 18), (21, 22), (16, 24), (11, 22), (10, 18)], liquid)
        c.line((13, 17), (13, 20), (255, 232, 228), 2)
        if name == 'drying_resistance': c.line((9, 23), (24, 8), accent, 2)
        if name == 'blood_transmission':
            c.line((8, 10), (23, 10), ink); c.line((21, 8), (23, 10), ink); c.line((21, 12), (23, 10), ink)
        if name == 'water_transmission': c.line((9, 24), (23, 24), ink)
    elif name in ('immune_masking', 'glycan_shield'):
        c.poly([(9, 10), (16, 8), (23, 10), (22, 18), (16, 24), (10, 18)], ink)
        c.poly([(12, 12), (16, 11), (20, 12), (19, 17), (16, 20), (13, 17)], (55, 30, 41))
        if name == 'immune_masking': c.line((10, 21), (22, 10), accent, 2)
        else:
            for x, y in [(12, 12), (20, 12), (16, 19)]: c.rect(x-1, y-1, 3, 3, accent)
    elif name == 'rapid_onset':
        c.poly([(17, 7), (10, 17), (15, 17), (13, 24), (23, 13), (18, 13), (21, 7)], ink)
    elif name == 'persistence':
        c.ring(16, 16, 7, ink); c.line((16, 10), (16, 16), accent, 2); c.line((16, 16), (21, 19), accent, 2)
    elif name == 'cough':
        c.poly([(9, 11), (15, 11), (17, 15), (15, 20), (10, 21)], ink)
        for x, y in [(20, 12), (23, 16), (20, 21)]: c.rect(x, y, 2, 2, accent)
    elif name == 'fever':
        c.rect(14, 8, 4, 12, ink); c.ring(16, 21, 4, ink)
        c.rect(15, 12, 2, 10, accent); c.rect(14, 20, 5, 3, accent)
    elif name == 'fatigue':
        c.rect(9, 11, 14, 11, ink); c.rect(11, 13, 10, 7, (55, 30, 41)); c.rect(23, 14, 2, 5, ink)
        c.rect(11, 16, 3, 4, accent)
    elif name == 'nausea':
        for y in (11, 16, 21):
            for x in range(9, 24): c.dot(x, y+round(2*math.sin((x-9)*.6)), ink)
    elif name == 'blindness':
        c.poly([(8, 16), (13, 12), (19, 12), (24, 16), (19, 20), (13, 20)], ink)
        c.rect(14, 14, 4, 4, (55, 30, 41)); c.line((9, 23), (23, 9), accent, 2)
    elif name == 'dizziness':
        for step in range(75):
            a = step * .17
            r = 1 + step * .085
            c.dot(round(16 + r * math.cos(a)), round(16 + r * math.sin(a)), ink)
        c.poly([(20, 8), (24, 10), (20, 12)], accent)
    elif name == 'headache':
        c.poly([(11, 10), (17, 8), (22, 12), (23, 18), (20, 21), (13, 22), (10, 18)], ink)
        c.poly([(17, 9), (13, 16), (17, 16), (15, 22), (22, 14), (18, 14)], accent)
    elif name == 'chills':
        for a, b in [((16, 8), (16, 24)), ((9, 12), (23, 20)), ((9, 20), (23, 12))]:
            c.line(a, b, ink)
        for x, y, dx, dy in [(16, 10, 3, 2), (16, 22, 3, -2)]:
            c.line((x, y), (x-dx, y-dy), accent); c.line((x, y), (x+dx, y-dy), accent)
        c.line((9, 9), (7, 12), accent); c.line((25, 20), (23, 24), accent)
    elif name == 'tinnitus':
        c.poly([(13, 10), (19, 8), (23, 12), (23, 17), (18, 23), (14, 23), (12, 20)], ink)
        c.poly([(15, 12), (19, 11), (21, 14), (18, 17), (16, 20)], (55, 30, 41))
        c.line((8, 12), (8, 19), accent); c.line((10, 14), (10, 17), accent)
    elif name == 'appetite_loss':
        c.poly([(11, 10), (20, 10), (23, 14), (21, 22), (11, 22), (9, 14)], ink)
        c.line((13, 12), (13, 19), accent); c.line((17, 12), (17, 19), accent)
        c.line((8, 24), (24, 8), accent, 2)
    elif name == 'vomiting':
        c.poly([(9, 9), (15, 9), (18, 13), (15, 18), (10, 20)], ink)
        c.line((17, 16), (23, 19), accent, 2)
        c.line((21, 19), (21, 23), accent, 2)
        c.rect(16, 24, 9, 1, ink)
    elif name == 'muscle_weakness':
        c.poly([(9, 18), (12, 10), (16, 10), (17, 15), (23, 14), (24, 21), (18, 23), (10, 22)], ink)
        c.line((12, 17), (20, 17), accent, 2); c.line((17, 20), (20, 17), accent)
    elif name == 'convulsions':
        c.ring(16, 10, 2, ink); c.line((16, 13), (16, 19), ink, 2)
        for a, b in [((16, 15), (10, 12)), ((16, 15), (22, 17)), ((16, 19), (11, 24)), ((16, 19), (21, 23))]: c.line(a, b, ink)
        c.poly([(9, 14), (7, 18), (10, 18), (8, 22)], accent)
        c.poly([(23, 9), (21, 13), (24, 13), (22, 17)], accent)
    elif name == 'coordination_loss':
        c.line((8, 12), (23, 12), ink, 2); c.poly([(8, 12), (13, 8), (13, 16)], ink)
        c.line((9, 21), (24, 21), accent, 2); c.poly([(24, 21), (19, 17), (19, 25)], accent)
    elif name == 'photophobia':
        c.ring(12, 12, 3, ink)
        for a, b in [((12, 7), (12, 5)), ((7, 12), (5, 12)), ((8, 8), (6, 6))]: c.line(a, b, ink)
        c.poly([(12, 20), (17, 16), (22, 16), (25, 20), (21, 23), (16, 23)], ink)
        c.line((12, 25), (25, 12), accent, 2)
    elif name == 'confusion':
        c.rect(10, 9, 12, 15, ink); c.rect(12, 11, 8, 11, (55, 30, 41))
        c.line((16, 10), (16, 15), ink); c.rect(11, 10, 4, 6, accent)
        c.line((9, 23), (23, 9), accent, 2)
    elif name == 'paralysis':
        c.ring(16, 9, 2, ink); c.line((16, 12), (16, 20), ink, 2)
        c.line((10, 15), (22, 15), ink); c.line((16, 20), (12, 25), ink); c.line((16, 20), (20, 25), ink)
        c.rect(9, 17, 15, 2, accent); c.rect(10, 21, 13, 2, accent)
    elif name == 'unconsciousness':
        c.ring(10, 18, 2, ink); c.line((13, 19), (24, 19), ink, 3)
        c.line((8, 23), (24, 23), accent)
        c.line((16, 9), (21, 9), ink); c.line((21, 9), (16, 14), ink); c.line((16, 14), (21, 14), ink)
    elif name == 'respiratory_distress':
        c.line((16, 8), (16, 17), ink, 2)
        c.poly([(13, 12), (10, 15), (9, 22), (14, 23), (14, 14)], ink)
        c.poly([(19, 12), (22, 15), (23, 22), (18, 23), (18, 14)], ink)
        c.line((8, 25), (24, 8), accent)
    elif name == 'organ_failure':
        c.poly([(16, 11), (12, 8), (8, 12), (9, 17), (16, 24), (23, 17), (24, 12), (20, 8)], ink)
        c.poly([(17, 10), (14, 15), (18, 16), (14, 22), (20, 16), (17, 14)], accent)
    elif name == 'neurological_syndrome':
        c.line((16, 10), (16, 22), ink, 2)
        for x, y in [(10, 10), (22, 10), (9, 20), (23, 20), (16, 8)]:
            c.line((16, 16), (x, y), ink); c.ring(x, y, 2, accent)
        c.ring(16, 16, 3, ink)
    elif name == 'critical_exhaustion':
        c.rect(9, 11, 14, 11, ink); c.rect(11, 13, 10, 7, (55, 30, 41)); c.rect(23, 14, 2, 5, ink)
        c.line((10, 24), (23, 9), accent, 2); c.rect(16, 14, 2, 4, accent); c.dot(16, 20, accent)
    elif name == 'climate_adaptation':
        c.ring(12, 12, 3, ink)
        for a in range(8):
            dx, dy = math.cos(a*math.pi/4), math.sin(a*math.pi/4)
            c.dot(round(12+dx*5), round(12+dy*5), accent)
        for a, b in [((20, 15), (20, 24)), ((16, 17), (24, 22)), ((16, 22), (24, 17))]: c.line(a, b, ink)
        c.line((8, 24), (24, 8), accent)
    elif name == 'water_resistance':
        c.poly([(9, 10), (16, 8), (23, 10), (22, 19), (16, 25), (10, 19)], ink)
        c.poly([(16, 11), (20, 18), (18, 21), (14, 21), (12, 18)], accent)
        c.dot(14, 17, (255, 240, 240))
    elif name == 'chemical_resistance':
        c.rect(12, 8, 8, 3, ink)
        c.poly([(14, 11), (18, 11), (18, 15), (23, 22), (9, 22), (14, 15)], ink)
        c.rect(12, 18, 8, 3, accent)
        c.line((20, 12), (24, 14), accent); c.line((24, 14), (21, 17), accent)
        c.rect(8, 24, 16, 1, ink)
    elif name == 'fire_resistance':
        c.poly([(9, 10), (16, 8), (23, 10), (22, 19), (16, 25), (10, 19)], ink)
        c.poly([(17, 10), (19, 16), (21, 15), (20, 21), (14, 22), (12, 18), (15, 15)], accent)
        c.poly([(16, 17), (18, 21), (15, 21)], (55, 30, 41))
    elif name == 'filtration_resistance':
        c.rect(10, 9, 13, 14, ink); c.rect(12, 11, 9, 10, (55, 30, 41))
        for x in (13, 16, 19): c.line((x, 11), (x, 20), ink)
        for y in (13, 17): c.line((12, y), (20, y), ink)
        c.line((7, 24), (24, 8), accent, 2)
    elif name == 'symptom_masking':
        c.poly([(9, 12), (16, 15), (23, 12), (22, 20), (16, 24), (10, 20)], ink)
        c.line((11, 17), (20, 17), accent); c.line((12, 20), (19, 20), accent)
        c.line((8, 10), (11, 8), ink); c.line((21, 8), (24, 10), ink)
    elif name == 'latency':
        c.line((10, 9), (22, 9), ink, 2); c.line((10, 23), (22, 23), ink, 2)
        c.poly([(12, 11), (20, 11), (16, 16)], ink)
        c.poly([(16, 17), (21, 22), (11, 22)], accent)
        c.line((12, 11), (20, 22), ink); c.line((20, 11), (12, 22), ink)
    elif name == 'false_signature':
        c.rect(10, 8, 12, 17, ink); c.rect(12, 10, 8, 13, (55, 30, 41))
        c.line((13, 12), (18, 12), accent)
        c.line((13, 16), (19, 16), ink)
        c.line((13, 20), (16, 20), accent)
        c.line((20, 18), (24, 22), accent); c.line((24, 18), (20, 22), accent)
    elif name == 'slow_progression':
        c.ring(14, 16, 5, ink); c.ring(14, 16, 2, accent)
        c.line((9, 22), (24, 22), ink, 2)
        c.line((22, 22), (23, 15), ink, 2)
        c.line((23, 15), (20, 12), accent); c.line((23, 15), (25, 12), accent)
    elif name == 'dormancy':
        c.ring(15, 16, 7, ink)
        c.poly([(18, 8), (14, 13), (14, 19), (18, 23), (24, 21), (24, 10)], (37, 23, 32))
        c.line((18, 12), (23, 12), accent); c.line((23, 12), (18, 17), accent); c.line((18, 17), (23, 17), accent)
    elif name == 'cyclic_activity':
        c.ring(16, 16, 6, ink)
        c.poly([(19, 7), (24, 11), (18, 12)], accent)
        c.poly([(13, 25), (8, 21), (14, 20)], accent)
        c.line((16, 13), (16, 19), accent); c.line((13, 16), (19, 16), accent)
    elif name in ('instability', 'genome_stability'):
        for y in range(9, 24):
            x = round(13+3*math.sin((y-9)*.5))
            c.dot(x, y, ink); c.dot(26-x, y, ink)
            if y % 3 == 0: c.line((min(x, 26-x), y), (max(x, 26-x), y), accent)
        if name == 'instability':
            c.poly([(23, 8), (18, 16), (22, 16), (18, 24), (26, 14), (22, 14)], accent)
        else:
            c.ring(22, 17, 3, ink); c.rect(18, 18, 8, 6, accent); c.rect(21, 20, 2, 3, ink)
    else:
        c.line((12, 10), (20, 10), ink, 2); c.line((20, 10), (20, 15), ink, 2)
        c.line((16, 15), (20, 15), ink, 2); c.rect(15, 18, 2, 2, ink); c.rect(15, 22, 2, 2, accent)
    return c


def kit_icon(amino, tier):
    c = Canvas()
    c.poly([(12, 3), (20, 3), (20, 10), (29, 26), (28, 29), (4, 29), (3, 26), (12, 10)], (45, 65, 77))
    c.poly([(14, 5), (18, 5), (18, 11), (27, 26), (26, 27), (6, 27), (5, 26), (14, 11)], (154, 203, 218, 180))
    fluid = (13, 77, 46) if amino else (28, 91, 194)
    c.poly([(11, 16), (21, 16), (26, 26), (6, 26)], fluid)
    c.line((11, 16), (21, 16), (40, 141, 85) if amino else (79, 175, 250), 1)
    c.rect(11, 2, 10, 3, (207, 227, 231)); c.line((13, 6), (13, 11), (226, 248, 255))
    c.line((11, 13), (6, 24), (226, 248, 255)); c.dot(21, 20, (104, 183, 139) if amino else (130, 201, 255))
    # Roman numerals sit on the dark liquid for contrast, not on the glass rim.
    start = 16-(tier*3-1)//2
    for i in range(tier):
        c.rect(start+i*3-1, 19, 3, 1, (248, 232, 181))
        c.rect(start+i*3, 19, 1, 6, (248, 232, 181))
        c.rect(start+i*3-1, 24, 3, 1, (248, 232, 181))
    return c


def model(name, texture):
    (MODELS / (name+'.json')).write_text(json.dumps({'parent': 'minecraft:item/generated',
            'textures': {'layer0': 'cbc_gc:item/'+texture}}, indent=2)+'\n', encoding='utf-8')


def main():
    icons = []
    module_icon('invalid').save(TEXTURES / 'pathogen_module.png')
    for name in MODULES:
        icon = module_icon(name); icons.append(icon)
        icon.save(TEXTURES / ('module_'+name+'.png'))
        model('module_'+name, 'module_'+name)
    base = {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'cbc_gc:item/pathogen_module'},
            'overrides': [{'predicate': {'cbc_gc:module_icon': i+1}, 'model': 'cbc_gc:item/module_'+name}
                          for i, name in enumerate(MODULES)]}
    (MODELS / 'pathogen_module.json').write_text(json.dumps(base, indent=2)+'\n', encoding='utf-8')
    for kind in ('amino_acid', 'nucleotide'):
        for tier, quality in enumerate(('basic', 'purified', 'precision'), 1):
            name = quality+'_'+kind+'_kit'
            icon = kit_icon(kind == 'amino_acid', tier); icons.append(icon)
            icon.save(TEXTURES / (name+'.png')); model(name, name)
    preview = Canvas(256)
    for i, icon in enumerate(icons):
        x0, y0 = (i%8)*32, (i//8)*32
        for y in range(32):
            for x in range(32): preview.dot(x0+x, y0+y, icon.pixels[y*32+x])
    preview.save(ROOT / 'tools/bio_icons_preview.png')
    front = Canvas()
    front.rect(0, 0, 32, 32, (42, 35, 42)); front.rect(2, 2, 28, 28, (70, 60, 66))
    front.rect(5, 5, 22, 13, (16, 13, 18)); front.rect(7, 7, 18, 1, (199, 43, 59))
    front.line((8, 13), (12, 13), (240, 74, 85)); front.line((12, 13), (14, 9), (240, 74, 85))
    front.line((14, 9), (17, 16), (240, 74, 85)); front.line((17, 16), (20, 12), (240, 74, 85))
    front.line((20, 12), (24, 12), (240, 74, 85)); front.rect(7, 22, 11, 3, (20, 16, 21))
    front.rect(23, 22, 3, 3, (45, 190, 130)); front.save(ASSETS / 'textures/block/blood_analyzer_front.png')
    back = Canvas(); back.rect(0, 0, 32, 32, (60, 51, 58)); back.rect(7, 7, 18, 18, (28, 24, 31))
    back.rect(10, 10, 12, 12, (135, 121, 106)); back.rect(13, 13, 6, 6, (40, 34, 39))
    back.save(ASSETS / 'textures/block/blood_analyzer_back.png')
    concentrate = Canvas()
    concentrate.poly([(8, 5), (23, 5), (26, 9), (25, 27), (7, 27), (6, 9)], (56, 71, 61))
    concentrate.rect(9, 8, 14, 16, (34, 107, 65))
    concentrate.rect(8, 4, 16, 4, (179, 185, 146))
    concentrate.line((10, 10), (10, 21), (110, 173, 113), 2)
    concentrate.rect(12, 13, 8, 8, (206, 203, 153))
    concentrate.poly([(14, 19), (14, 16), (19, 14), (18, 18)], (27, 92, 49))
    concentrate.save(TEXTURES / 'organic_concentrate.png')
    print(f'Generated {len(MODULES)} module pictograms, invalid-module icon, 6 flasks and item models.')


if __name__ == '__main__':
    main()
