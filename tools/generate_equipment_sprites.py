"""Original 16 px equipment sprites. See EQUIPMENT_ART.md for Create style references."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/cbc_gc'
ITEMS = ASSETS / 'textures/item'
METAL = dict(zip('#kstmhw', '1d202a 323541 505864 74858c 9daeb0 c9d8d6 f6faf0'.split()))


def sprite(rows, colors):
    palette = METAL | colors
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        assert y < 16 and len(row) == 16, row
        for x, pixel in enumerate(row):
            if pixel != '.':
                image.putpixel((x, y), (*bytes.fromhex(palette[pixel]), 255))
    return image


def equipment():
    sprite([
        '................',
        '................',
        '......aaaa......',
        '...aaawwwwaaa...',
        '.aawwhhhhhhwwaa.',
        'ahwbfffbfffbfwha',
        'm.wcbbbbbbbbch.m',
        's.hfwwwhhhhfbh.s',
        't.hcbbbbbbbbch.t',
        '.mhbfhhhhfffbhm.',
        '.thccbbbbbbccmt.',
        '..tmhffffffhmt..',
        '...aammmmmmaa...',
        '.....aaaaaa.....',
        '................',
        '................',
    ], {'a':'395361','b':'71bfd0','c':'4c94ad','f':'b0e8ed'}).save(ITEMS/'medical_mask.png')
    sprite([
        '......####......',
        '.....#hhhh#.....',
        '.....#rrRd#.....',
        '.....#RrRd#.....',
        '.....#kmts#.....',
        '....#hwwwhm#....',
        '...#whhfffbm#...',
        '...#wfbbbbbc#...',
        '...#whwwwhhm#...',
        '...#whwRRwhm#...',
        '...#whrrrrhm#...',
        '...#hhwRRwhm#...',
        '...#fbbbbbbc#...',
        '...#hfffbbbc#...',
        '....#sccccs#....',
        '.....######.....',
    ], {'R':'d34036','r':'f55a44','d':'943536','f':'92dee0','b':'46acba','c':'25657a'}).save(ITEMS/'equipment_antiseptic.png')
    fabric = Image.new('RGBA',(16,16))
    draw = ImageDraw.Draw(fabric)
    for y, color in enumerate(('effcf8','c5f3f5','76bccd','9fe5ee','64adbf','8ed2dd','50889f','cee9e4')):
        draw.line((0,y,15,y),fill='#'+color)
    for x in (0,15):
        draw.line((x,0,x,7),fill='#e3f6eb')
    draw.line((4,0,11,0),fill='#fafffe')
    fabric.save(ITEMS/'medical_mask_fabric.png')
    def patch(a,b,uv):
        return {'from':a,'to':b,'faces':{side:{'texture':'#fabric','uv':uv}
                for side in ('up','down','north','south','east','west')}}
    # CustomHeadLayer moves the pivot to the centre of an 8x8 head and scales items by 5/8.
    elements=[patch([2.4,1.3,.05],[13.6,6.35,1.7],[0,0,16,8])]
    for x in (.56,13.55):
        elements.append(patch([x,1.65,.6],[x+1.89,6.3,1.72],[0,0,4,8]))
        sx=.55 if x<8 else 14.76
        elements.append(patch([sx,1.85,1.4],[sx+.69,6.1,3.8],[0,0,6,8]))
        for y in (2.15,5.25):
            elements.append(patch([sx,y,3.8],[sx+.69,y+.75,10.1],[0,0,12,1]))
        elements.append(patch([sx,2.15,10.1],[sx+.69,6,10.9],[0,0,1,1]))
    model={'loader':'neoforge:separate_transforms','gui_light':'front',
           'textures':{'particle':'cbc_gc:item/medical_mask'},
           'base':{'parent':'minecraft:item/generated','textures':{'layer0':'cbc_gc:item/medical_mask'}},
           'perspectives':{'head':{'textures':{'fabric':'cbc_gc:item/medical_mask_fabric'},'elements':elements}}}
    (ASSETS/'models/item/medical_mask.json').write_text(json.dumps(model,indent=2)+'\n',encoding='utf-8')


def cartridges():
    # Recessed perforated cap, rolled rim, coloured band, threaded neck.
    colors = {
        'biological':'dbfa95 8bc143 416827',
        'blood':'ffac86 dc5549 812e3b',
        'acid':'fff193 e0b02e 9d591c',
        'simple':'a0e2ff 438bda 2c467b',
        'organic':'ffce9d b7754c 734035',
        'universal':'f7c4ff b276df 694286',
    }
    for name,palette in colors.items():
        image=sprite([
            '................',
            '.....######.....',
            '...##whhhhm##...',
            '..#hmsktktstt#..',
            '.#wmk#t#t#tkmt#.',
            '.#httststststm#.',
            '.#mhmsk#kssmtk#.',
            '.#swmhhhhmmtks#.',
            '.#athmmmmtskcb#.',
            '.#bAasssskcbbc#.',
            '..#baAaaabbbc#..',
            '...#sbbbbccs#...',
            '....##ksst##....',
            '.....#hmtk#.....',
            '......####......',
            '................',
        ],dict(zip('Abc',palette.split())) | {'a':palette.split()[0]})
        if name=='universal':
            for x,c in enumerate(('ed5255','ffc958','85ce67','67bffd'),6):
                image.putpixel((x,10),(*bytes.fromhex(c),255))
        image.save(ITEMS/f'filter_{name}.png')
    for used in (False,True):
        laboratory(used).save(ITEMS/(('spent_' if used else '')+'laboratory_filter.png'))


def laboratory(used):
    palette='b09b79 81684e 503b35' if used else 'fff6d8 d7c4a4 98755a'
    return sprite([
            '................',
            '......#####.....',
            '....##hmmtt#....',
            '...#hhk##kmm#...',
            '...#mhmttmmt#...',
            '...#smmmmtsk#...',
            '...#abcacbcb#...',
            '...#abcacbcb#...',
            '...#abcacbcb#...',
            '...#abcacbcb#...',
            '...#abcacbcb#...',
            '...#hmabcbst#...',
            '...#tmhhmmts#...',
            '....#stttsk#....',
            '.....######.....',
            '................',
        ],dict(zip('abc',palette.split())))


def plates():
    sprite([
        '................',
        '................',
        '........##......',
        '......##wh#.....',
        '.....#hmmhs#....',
        '...##hmhhtsk#...',
        '..#hwhmtsmtss#..',
        '..#mmtsmhsksk#..',
        '.#hmtmhhmtsk#...',
        '.#tsmmttskk#....',
        '..#sksskk##.....',
        '...######.......',
        '................',
    ],{'m':'879a80','t':'687b64','h':'c2cba8','s':'435547','k':'313b36'}).save(ITEMS/'seva_semi_product.png')
    sprite([
        '................',
        '.........####...',
        '........#hhmt#..',
        '.......#hwmsts#.',
        '.......#mht#ts#.',
        '.......#tstsmk#.',
        '......#m#sskk#..',
        '.....#hms###....',
        '....#m#sk#......',
        '...#hmsk#.......',
        '..#m#sk#........',
        '.#hmsk#.........',
        '.#msk#..........',
        '..###...........',
        '................',
    ],{}).save(ITEMS/'seva_bolt.png')
    stages=['framework','incomplete_preform','preform','quenched_base','incomplete_plate','composite_plate','composite_plate_passivated']
    for n,name in enumerate(stages):
        # Isometric cloth/metal sandwich, aligned to Create's sheet perspective.
        layer=sprite([
            '................',
            '.......###......',
            '.....##whm##....',
            '....#whAAAmh#...',
            '..##hmAABBBtm#..',
            '.#whAABBBCCstm#.',
            '#hmAABBBCCCsktm#',
            '#mhABBCCCCsstts#',
            '#tmhBCCCCsstmsk#',
            '.#tmhCCsstmssk#.',
            '..#smhtmmsskk#..',
            '...#stmmssk##...',
            '....#stssk#.....',
            '.....#skk#......',
            '......###.......',
            '................',
        ],dict(zip('ABC',('bad8d0 80b5b3 518586' if n<3 else '9ed9ef 639bb9 416882' if n==3 else
                           '9aaab0 667682 414a59' if n<6 else '87cace 43818a 315969').split())))
        draw=ImageDraw.Draw(layer)
        if n<2:
            draw.polygon([(3,6),(8,3),(12,6),(6,10)],fill=(0,0,0,0))
            draw.line((5,5,10,8),fill='#475566')
            draw.line((5,4,10,7),fill='#aebebe')
        if n in (1,2):
            for i in range(n):
                x=4+i*3
                draw.line((x,7+i,x+5,4+i),fill='#2d554a')
                draw.line((x,6+i,x+5,3+i),fill='#a1cc92')
        if n>=4:
            draw.line((2,7,6,10),fill='#c7dce0')
            draw.line((7,10,13,6),fill='#293242')
            for x,y in [(3,6),(8,3),(12,6),(6,9)][:2 if n==4 else 4]:
                draw.point((x,y+1),fill='#30343f')
                draw.point((x,y),fill='#fff5cf')
            for i in range(4):
                draw.point((4+i,10+i//2),fill='#67e0de' if n==6 else '#9c7550')
        layer.save(ITEMS/f'seva_{name}.png')


if __name__=='__main__':
    equipment()
    cartridges()
    plates()
