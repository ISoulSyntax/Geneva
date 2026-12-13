"""Bioworkbench: mechanical arm, brass casing and pressure dial motifs from Create 6.0.10."""
from PIL import Image, ImageDraw
from generate_base_material_assets import ASSETS, write_json
from generate_station_atlas import Atlas, COLORS, paint


def biohazard(draw,left,top):
    # A pixel version of the original black trefoil. Keep the centre and all three gaps open.
    rows=["....##.##....","...#.....#...","...#.....#...","...#.###.#...",
          "...##...##...","..####.####..",".#...#.#...#.","#..#.###.#..#",
          "....#.#.#....","....##.##....","..###...###.."]
    for y,row in enumerate(rows,top):
        for x,ch in enumerate(row,left):
            if ch=="#":draw.point((x,y),"#211c20")


def surface(kind,w,h):
    if kind=="white":return Image.new("RGB",(w,h),"white")
    if kind=="hazard":
        im=paint("dark",w,h)
        d=ImageDraw.Draw(im)
        for y in range(1,19):
            radius=round((y-1)*.54)
            d.line((10-radius,y,10+radius,y),"#ffda32")
            d.point((10-radius,y),"#ffef7a")
        biohazard(d,4,7)
        for x in (1,19):
            for y in (1,19):d.point((x,y),"#b2b4a4")
        return im
    if kind=="fascia":
        im=paint("back",w,h)
        d=ImageDraw.Draw(im)
        for x in (3,w-7):
            for y in range(5,h-3,3):
                d.line((x,y,x+3,y),COLORS["dark"][0])
                d.line((x,y+1,x+3,y+1),COLORS["copper"][3])
        return im
    return paint(kind,w,h)


def main():
    atlas=Atlas("bio_workbench")
    b=atlas.box
    body=[b(0,0,0,32,4,32,"dark",down="iron"),
          b(1,4,1,31,6,31,"brass",down=None),b(3,6,3,29,25,29,"aluminum",north="fascia",up=None,down=None),
          b(1,25,1,31,28,31,"brass",north="carriage"),
          b(2,28,2,30,30,30,"edge",up="worktop",down=None),
          b(11,10,2,21,21,3,"teal"),b(12,13,1,19,20,2,"brass",north="dial"),
          b(13,11,1,17,12,2,"jade"),b(18,11,1,20,12,2,"red"),
          b(7,7,29,25,25,31,"iron",south="socket"),
          b(8,30,8,24,32,24,"dark"),b(9,32,9,23,33,23,"copper"),
          b(13,33,14,14,38,18,"brass"),b(18,33,14,19,38,18,"brass")]
    for x,face in [(0,"west"),(31,"east")]:
        body.append(b(x,5,7,x+1,26,28,"dark",**{face:"hazard"}))
        edge=1 if x==0 else 29
        body.append(b(edge,6,7,edge+2,25,28,"aluminum"))
    for x in (1,29):
        body.extend([b(x,8,4,x+2,23,6,"aluminum"),
                     b(x,6,3,x+2,8,7,"brass"),b(x,23,3,x+2,25,7,"brass")])
    for x,z in [(5,22),(27,22),(16,29)]:
        body.append(b(x-2,30,z-2,x+2,32,z+2,"brass"))
    # Only the length of these links changes. Cap details live on unscaled joints.
    parts={"body":body,
           "support":[b(-1,0,-1,1,32,1,"rod_brass",up="brass",down="brass")],
           "beam":[b(-.5,0,-.5,.5,32,.5,"rod_aluminum",up="aluminum",down="aluminum")],
           "joint":[b(-2,-2,-2,2,2,2,"brass"),b(-1,-1,-3,1,1,-2,"dark"),
                    b(-1,-1,2,1,1,3,"steel")],
           "grip":[b(-3,-1,2,3,1,3,"steel"),b(-3,-1,-1,-2,1,2,"brass"),b(2,-1,-1,3,1,2,"brass")],
           "shaft":[b(-4,-4,-1,4,4,0,"iron",south="shaft")],
           "liquid":[b(-1,-1,-1,1,1,1,"white")]}
    item=body.copy()
    for x,z,h,axis,angle in [(5,22,44,"z",22.5),(27,22,44,"z",-22.5),(16,29,50,"x",22.5)]:
        for part in [b(x-1,32,z-1,x+1,h,z+1,"brass"),b(x-2,h,z-2,x+2,h+4,z+2,"brass"),
                     b(x-1,h+1,z-10,x+1,h+3,z-2,"aluminum"),b(x-2,h,z-13,x+2,h+4,z-10,"brass")]:
            part["rotation"]={"origin":[x/2,16,z/2],"axis":axis,"angle":angle}
            item.append(part)
    atlas.pack(surface,size=256)
    for name,pieces in parts.items():
        atlas.model("block/bio_lab/"+name,pieces)
    for name in ("bio_workbench","bio_workbench_part"):
        write_json(ASSETS/f"models/block/{name}.json",{"textures":{"particle":"create:block/brass_casing"},"elements":[]})
    atlas.model("item/bio_workbench",item,display={
        "gui":{"rotation":[25,225,0],"translation":[0,-2,0],"scale":[.48]*3},
        "ground":{"scale":[.3]*3},"fixed":{"scale":[.45]*3},
        "thirdperson_righthand":{"rotation":[65,45,0],"scale":[.3]*3},
        "firstperson_righthand":{"rotation":[0,45,0],"scale":[.32]*3}})


if __name__=="__main__":
    main()
