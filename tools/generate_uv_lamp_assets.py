"""Scoped industrial UV fitting: new resources only, no regeneration of existing textures or recipes."""
import json
import math
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT/'src/main/resources/assets/cbc_gc'
DATA = ROOT/'src/main/resources/data'

def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')

def box(a, b, texture='metal', faces=None, glow=False, rotation=None):
    dims = [b[i]-a[i] for i in range(3)]
    result = {'from': a, 'to': b, 'faces': {}}
    for face in faces or ('up', 'down', 'north', 'south', 'east', 'west'):
        w, h = (dims[0], dims[2]) if face in ('up', 'down') else (dims[2], dims[1]) if face in ('east', 'west') else (dims[0], dims[1])
        uv = [0, 0, max(.1, w), max(.1, h)] if texture not in ('tube', 'halo') else [0, 0, 16, 16]
        result['faces'][face] = {'texture': '#'+texture, 'uv': uv}
    if glow:
        result.update({'shade': False, 'neoforge_data': {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}})
        for face in result['faces'].values():
            face['tintindex'] = 0
    if rotation:
        result['rotation'] = rotation
    return result

def main():
    textures = ASSETS/'textures/block'
    textures.mkdir(parents=True, exist_ok=True)
    for name, palette in [('uv_lamp_metal', [(47, 55, 61), (63, 72, 79), (80, 91, 97), (102, 115, 121)]),
                          ('uv_lamp_reflector', [(83, 97, 108), (108, 127, 139), (140, 160, 168), (164, 183, 188)]),
                          ('uv_lamp_socket', [(28, 34, 39), (42, 50, 56), (64, 75, 83), (85, 98, 106)])]:
        im = Image.new('RGB', (16, 16), palette[1])
        for y in range(16):
            for x in range(16):
                index = 3 if y == 0 else 2 if y in (1, 8) else 0 if y in (6, 15) else 1
                im.putpixel((x, y), palette[index])
        im.save(textures/(name+'.png'))
    for on in (False, True):
        # One flat texel avoids repeating stripes on each of the tube's eight faces.
        im = Image.new('RGB', (1, 1), (125, 220, 255) if on else (100, 118, 158))
        # Store at atlas-safe 16px to preserve global mipmap level4.
        im.resize((16, 16), Image.Resampling.NEAREST).save(textures/('uv_lamp_tube_on.png' if on else 'uv_lamp_tube_off.png'))
    # Optional LabPBR emission for supporting shader packs. Vanilla ignores this companion map.
    Image.new('RGBA', (16, 16), (30, 4, 0, 254)).save(textures/'uv_lamp_tube_on_s.png')

    housing = [box([0, 0, 5.5], [16, .8, 10.5]),
               box([2, .8, 6.2], [14, 1.05, 9.8], 'reflector'),
               box([0, .8, 5.5], [16, 1.35, 6.2]), box([0, .8, 9.8], [16, 1.35, 10.5])]
    for x in (0, 13.6):
        housing.append(box([x, .8, 6.2], [x+2.4, 4, 9.8]))
        housing.append(box([x+.4, 1.8, 6.65], [x+2, 3.7, 9.35], 'socket'))
        for z in (5.7, 9.85):
            housing.append(box([x+.85, .8, z], [x+1.55, 1.15, z+.45], 'reflector'))
            housing.append(box([x+1.15, 1.15, z+.08], [x+1.25, 1.16, z+.37], 'socket', ['up']))
    # True eight-sided prism: four axial faces and four rotated bevel faces, no solid neon cuboid.
    def tube_elements(on):
        result = [box([2, 3.5, 7.7], [14, 3.5, 8.3], 'tube', ['up'], on),
                  box([2, 2.1, 7.7], [14, 2.1, 8.3], 'tube', ['down'], on),
                  box([2, 2.5, 7.3], [14, 3.1, 7.3], 'tube', ['north'], on),
                  box([2, 2.5, 8.7], [14, 3.1, 8.7], 'tube', ['south'], on)]
        for sign in (-1, 1):
            for angle in (-45, 45):
                y = 2.8+sign/math.sqrt(2)
                result.append(box([2, y, 8-math.sqrt(.32)/2], [14, y, 8+math.sqrt(.32)/2], 'tube',
                                  ['up' if sign > 0 else 'down'], on,
                                  {'origin': [8, 2.8, 8], 'axis': 'x', 'angle': angle, 'rescale': False}))
        return result
    models = ASSETS/'models/block'
    write(models/'uv_lamp_housing.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
        'textures': {'metal': 'cbc_gc:block/uv_lamp_metal', 'reflector': 'cbc_gc:block/uv_lamp_reflector', 'socket': 'cbc_gc:block/uv_lamp_socket', 'particle': 'cbc_gc:block/uv_lamp_metal'}, 'elements': housing})
    for on in (False, True):
        write(models/('uv_lamp_tube_on.json' if on else 'uv_lamp_tube_off.json'), {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
            'ambientocclusion': not on, 'textures': {'tube': 'cbc_gc:block/uv_lamp_tube_on' if on else 'cbc_gc:block/uv_lamp_tube_off', 'particle': 'cbc_gc:block/uv_lamp_metal'},
            'elements': tube_elements(on)})
    for on in (False, True):
        # Charged tube is drawn by the BER; local light is drawn on receiving surfaces.
        children = {'housing': {'parent': 'cbc_gc:block/uv_lamp_housing'}}
        if not on:
            children['tube'] = {'parent': 'cbc_gc:block/uv_lamp_tube_off'}
        write(models/('uv_lamp_on.json' if on else 'uv_lamp_off.json'), {'parent': 'minecraft:block/block', 'loader': 'neoforge:composite',
            'textures': {'particle': 'cbc_gc:block/uv_lamp_metal'}, 'children': children})
    variants = {}
    for face, pitch in [('floor', 0), ('wall', 90), ('ceiling', 180)]:
        for facing, yaw in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
            for on in (False, True):
                variants[f'face={face},facing={facing},lit={str(on).lower()}'] = {'model': 'cbc_gc:block/uv_lamp_on' if on else 'cbc_gc:block/uv_lamp_off', 'x': pitch, 'y': yaw}
    write(ASSETS/'blockstates/uv_lamp.json', {'variants': variants})
    write(ASSETS/'models/item/uv_lamp.json', {'parent': 'cbc_gc:block/uv_lamp_off', 'display': {
        'gui': {'rotation': [35, 135, 0], 'translation': [0, 3, 0], 'scale': [1, 1, 1]},
        'ground': {'translation': [0, 3, 0], 'scale': [.5, .5, .5]},
        'fixed': {'rotation': [0, 90, 0], 'translation': [0, 0, -3]}}})
    write(DATA/'cbc_gc/loot_table/blocks/uv_lamp.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
        'entries': [{'type': 'minecraft:item', 'name': 'cbc_gc:uv_lamp'}]}]})
    write(DATA/'cbc_gc/recipe/uv_lamp.json', {'type': 'minecraft:crafting_shaped', 'category': 'redstone', 'pattern': ['IGI', 'AAA'],
        'key': {'I': {'item': 'minecraft:iron_nugget'}, 'G': {'item': 'minecraft:glass_pane'}, 'A': {'item': 'cbc_gc:aluminum_ingot'}},
        'result': {'id': 'cbc_gc:uv_lamp', 'count': 1}})
    tag = DATA/'minecraft/tags/block/mineable/pickaxe.json'
    content = json.loads(tag.read_text(encoding='utf-8-sig'))
    if 'cbc_gc:uv_lamp' not in content['values']:
        content['values'].append('cbc_gc:uv_lamp')
    write(tag, content)
    texts = {
        'block.cbc_gc.uv_lamp': ('Ультрафиолетовая лампа', 'Ultraviolet lamp'),
        'goggles.cbc_gc.uv_lamp.required': ('Для включения: %s ×1', 'To activate: %s ×1'),
        'goggles.cbc_gc.uv_lamp.remaining': ('Осталось: %s', 'Remaining: %s'),
        'subtitles.cbc_gc.uv_lamp_hum': ('Электрическое гудение лампы', 'Lamp hums'),
        'tooltip.cbc_gc.uv_resistance': ('Шанс пережить полный цикл УФ на депо: %s%%. Не защищает от антисептиков и нагрева.', 'Chance to survive a full UV cycle on a depot: %s%%. Does not protect against antiseptics or heat.'),
    }
    for i, language in enumerate(('ru_ru', 'en_us')):
        path = ASSETS/'lang'/f'{language}.json'
        words = json.loads(path.read_text(encoding='utf-8-sig'))
        words.update({k: pair[i] for k, pair in texts.items()})
        path.write_text(json.dumps(words, ensure_ascii=False, indent=4)+'\n', encoding='utf-8')
    print('Generated UV lamp only: 24 states, housing/light-blue tube, no halo planes, scoped textures, recipe, loot and ru/en.')

if __name__ == '__main__':
    main()
