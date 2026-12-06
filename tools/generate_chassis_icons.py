"""Original 32px chassis sprites and NEW recipes. Existing recipe files are never overwritten."""
from generate_bio_icons import Canvas, ASSETS, TEXTURES, MODELS, ROOT, model
import math
import json

GROUPS = {
    'genome': ['dsdna', 'ssdna', 'dsrna', 'ssrna_plus', 'ssrna_minus', 'ssrna_rt'],
    'capsid': ['icosahedral', 'helical', 'bullet', 'brick', 'conical', 'pleomorphic'],
    'envelope': ['naked', 'lipid', 'double_layer', 'pseudo'],
    'surface': ['classic', 'enzymatic', 'double_lock', 'glycan'],
}


def draw(kind, variant):
    c = Canvas()
    ink = (216, 230, 239)
    colors = {'genome': (87, 164, 236), 'capsid': (227, 165, 78),
              'envelope': (81, 188, 157), 'surface': (195, 124, 218)}
    color = colors[kind]
    if kind == 'genome':
        rna = 'rna' in variant
        color = (99, 216, 153) if rna else color
        if variant == 'ssrna_rt': color = (196, 125, 235)
        c.poly([(6, 3), (23, 3), (26, 6), (26, 27), (6, 27)], (25, 37, 50))
        c.line((7, 3), (22, 3), color); c.line((6, 4), (6, 26), color)
        double = variant.startswith('ds')
        for y in range(6, 25):
            x = round(16+5*math.sin((y-6)*.48))
            c.rect(x, y, 2, 1, color)
            if double:
                xx = 32-x
                c.rect(xx, y, 2, 1, ink)
                if y % 3 == 0: c.line((min(x, xx)+1, y), (max(x, xx), y), (71, 97, 122))
        if variant.endswith('plus') or variant.endswith('minus'):
            c.rect(21, 21, 10, 9, (24, 57, 46))
            c.rect(23, 25, 6, 2, ink)
            if variant.endswith('plus'): c.rect(25, 23, 2, 6, ink)
        if variant.endswith('rt'):
            c.ring(24, 24, 6, color)
            c.poly([(24, 16), (29, 19), (24, 22)], ink)
        if variant == 'ssdna': c.rect(10, 25, 10, 2, color)
    elif kind == 'capsid':
        if variant == 'icosahedral':
            points = [(16, 2), (28, 9), (28, 22), (16, 29), (4, 22), (4, 9)]
            c.poly(points, (69, 48, 32))
            for a, b in zip(points, points[1:]+points[:1]): c.line(a, b, color, 1)
            for p in points: c.line(p, (16, 15), color)
            c.line((4, 9), (28, 9), ink); c.line((4, 22), (28, 22), ink)
        elif variant == 'helical':
            c.poly([(12, 2), (20, 2), (24, 7), (24, 24), (20, 29), (12, 29), (8, 24), (8, 7)], (77, 53, 32))
            for y in range(5, 27, 4): c.line((9, y+2), (22, y-1), color, 2)
            c.line((9, 6), (9, 24), ink)
        elif variant == 'bullet':
            c.poly([(16, 2), (22, 5), (25, 11), (25, 28), (7, 28), (7, 11), (10, 5)], (79, 48, 30))
            c.line((10, 10), (16, 4), color, 2); c.line((8, 12), (8, 27), color, 2)
            for y in (16, 21, 26): c.line((11, y), (24, y), ink)
        elif variant == 'brick':
            c.rect(3, 7, 26, 19, color); c.rect(5, 9, 22, 15, (81, 52, 39))
            for y in (13, 18): c.line((5, y), (26, y), ink)
            for x, y in ((12, 9), (21, 9), (8, 14), (17, 14), (12, 19), (21, 19)): c.line((x, y), (x, y+4), color)
        elif variant == 'conical':
            c.poly([(16, 2), (29, 27), (3, 27)], (74, 47, 33))
            for x in (4, 10, 16, 22, 28): c.line((16, 3), (x, 27), color)
            for y in (15, 21, 27): c.line((round(16-(y-2)*.5), y), (round(16+(y-2)*.5), y), ink)
        else:
            points = [(6, 5), (15, 3), (23, 7), (29, 14), (25, 25), (16, 29), (8, 25), (3, 17)]
            c.poly(points, (75, 48, 43))
            for a, b in zip(points, points[1:]+points[:1]): c.line(a, b, color, 2)
            for x, y in ((10, 12), (20, 12), (15, 22)): c.ring(x, y, 3, ink)
    elif kind == 'envelope':
        c.ring(16, 16, 7, (47, 86, 72))
        if variant == 'naked':
            for i in range(8):
                a = i*math.pi/4
                c.rect(round(15+11*math.cos(a)), round(15+11*math.sin(a)), 3, 3, ink)
            c.line((5, 28), (28, 5), (215, 94, 99), 2)
        else:
            c.ring(16, 16, 12, color); c.ring(16, 16, 11, ink)
            if variant == 'double_layer': c.ring(16, 16, 8, color); c.ring(16, 16, 7, ink)
            if variant == 'pseudo':
                for y in range(2, 30, 3): c.rect(16, y, 15, 1, (0, 0, 0, 0))
                c.line((16, 3), (16, 28), color)
                c.rect(21, 14, 8, 2, ink); c.poly([(25, 11), (30, 15), (25, 19)], color)
            else:
                for i in range(12):
                    a = i*math.pi/6
                    c.rect(round(15+12*math.cos(a)), round(15+12*math.sin(a)), 2, 2, color)
    else:
        if variant == 'double_lock':
            for x, y in ((10, 12), (22, 20)):
                c.ring(x, y-3, 5, color); c.rect(x-5, y-1, 11, 9, (71, 41, 85))
                c.rect(x-1, y+1, 3, 5, ink)
            c.line((13, 15), (19, 17), color, 2)
        elif variant == 'glycan':
            for x, y in ((9, 10), (22, 10), (16, 21)):
                pts = [(round(x+6*math.cos(i*math.pi/3)), round(y+6*math.sin(i*math.pi/3))) for i in range(6)]
                c.poly(pts, (64, 37, 76))
                for a, b in zip(pts, pts[1:]+pts[:1]): c.line(a, b, color)
            c.line((9, 10), (16, 21), ink); c.line((22, 10), (16, 21), ink)
        else:
            c.ring(16, 16, 7, color)
            for i in range(8):
                a = i*math.pi/4
                p = (round(16+8*math.cos(a)), round(16+8*math.sin(a)))
                q = (round(16+14*math.cos(a)), round(16+14*math.sin(a)))
                c.line(p, q, ink, 2)
                if variant == 'enzymatic':
                    for delta in (-.5, .5): c.line(q, (round(q[0]-4*math.cos(a+delta)), round(q[1]-4*math.sin(a+delta))), color)
    return c


def new_recipe(name, inputs):
    path = ROOT / 'src/main/resources/data/cbc_gc/recipe/bio' / (name+'.json')
    if path.exists(): return
    path.write_text(json.dumps({'type': 'minecraft:crafting_shapeless',
        'ingredients': [{'item': s if ':' in s else 'cbc_gc:'+s} for s in inputs],
        'result': {'id': 'cbc_gc:'+name, 'count': 1}}, indent=2)+'\n', encoding='utf-8')
    advancement = ROOT / 'src/main/resources/data/cbc_gc/advancement/recipes/bio' / (name+'.json')
    advancement.write_text(json.dumps({'parent': 'minecraft:recipes/root',
        'criteria': {'material': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['cbc_gc:'+inputs[0]]}]}},
                     'known': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': 'cbc_gc:bio/'+name}}},
        'requirements': [['material', 'known']], 'rewards': {'recipes': ['cbc_gc:bio/'+name]}}, indent=2)+'\n', encoding='utf-8')


def main():
    preview = Canvas(256)
    for row, (kind, variants) in enumerate(GROUPS.items()):
        for col, variant in enumerate(variants):
            name = kind+'_'+variant
            icon = draw(kind, variant); icon.save(TEXTURES / (name+'.png')); model(name, name)
            for y in range(32):
                for x in range(32): preview.dot(col*40+x+4, row*48+y+8, icon.pixels[y*32+x])
    preview.save(ROOT / 'tools/chassis_icons_preview.png')
    n, a = 'basic_nucleotide_kit', 'basic_amino_acid_kit'
    recipes = {
        'genome_ssdna': [n, n, 'aluminum_ingot'], 'genome_dsrna': [n, n, 'silicon_crystal'],
        'genome_ssrna_minus': [n, n, 'salt'], 'genome_ssrna_rt': [n, n, 'create:precision_mechanism'],
        'capsid_bullet': [a, a, 'aluminum_hose'], 'capsid_brick': [a, a, 'aluminum_block'],
        'capsid_conical': [a, a, 'silicon_crystal', 'aluminum_dust'],
        'capsid_pleomorphic': [a, a, 'organic_concentrate'],
        'envelope_double_layer': [a, a, 'organic_concentrate', 'salt'],
        'envelope_pseudo': [a, 'purified_amino_acid_kit', 'organic_concentrate'],
        'surface_double_lock': [a, n, 'silicon_crystal'],
        'surface_glycan': [a, 'organic_concentrate', 'organic_concentrate'],
    }
    for name, inputs in recipes.items(): new_recipe(name, inputs)
    print('Generated 20 distinct chassis sprites/models and missing recipes only.')


if __name__ == '__main__': main()
