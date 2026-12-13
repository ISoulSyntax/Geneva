"""A sealed saline pouch. Draw the four menisci into the skin, avoiding coincident decals."""
from PIL import Image, ImageDraw
from generate_station_atlas import Atlas, paint


def saline(kind,w,h):
    if not kind.startswith("bag"):return paint(kind,w,h)
    level=int(kind[-1])
    im=Image.new("RGB",(w,h),"#96b6be")
    d=ImageDraw.Draw(im)
    top=h-1-[0,2,4,6,8][level]
    d.rectangle((1,1,w-2,h-2),"#cbdfdf")
    d.rectangle((1,top,w-2,h-2),"#3497b7")
    d.line((1,top,w-2,top),"#77e4ec")
    d.line((0,0,w-1,0),"#eefdf5")
    d.line((0,h-1,w-1,h-1),"#578294")
    d.line((1,1,1,h-4),"#f3ffff")
    if w>=9:
        d.line((2,1,4,1),"#e4f7f3")
        for y in range(2,h-1,2):d.line((w-2-y%4//2,y,w-2,y),"#456071")
        d.rectangle((2,2,6,6),"#fff5d6")
        d.line((3,4,5,4),"#157576");d.line((4,3,4,5),"#157576")
        d.line((2,7,6,7),"#16566b")
        d.point((2,h-3),"#95e8e2")
    return im


def drip():
    atlas=Atlas("iv_drip")
    b=atlas.box
    stand=[b(1,-13,13,3,26,15,"steel"),b(0,-16,12,4,-13,16,"brass"),
           b(1,26,13,3,28,29,"steel"),b(1,24,25,3,26,27,"brass")]
    models=[stand]
    for fill in range(1,5):
        models.append(stand+[b(1,23,22,3,24,30,"cream"),b(1,22,21,3,23,31,"glass"),
                      b(0,12,21,4,22,31,"bag"+str(fill),up="glass",down="glass"),
                      b(1,11,22,3,12,30,"glass"),b(1,9,25,3,11,27,"brass"),
                      b(2,-6,26,3,9,27,"cream"),b(2,-7,26,3,-6,32,"cream"),b(2,-9,31,3,-7,32,"cream")])
    atlas.pack(saline)
    for fill,parts in enumerate(models):
        atlas.model("block/iv_drip_"+str(fill),parts,"cbc_gc:block/aluminum_block",
                    display={"gui":{"rotation":[25,30,0],"translation":[0,2,0],"scale":[.58]*3}})


def bags(sprite):
    for filled in (False,True):
        middle=[".bWGwwwwwGim",".bWgwwtwwgim",".bWgwtttwgim",".bWgwwtwwgim",
                ".bwgwwwwwgim",".bwgtntntgim",".bgggggggGim",".bmiiiggiiim"] if filled else [
                ".bW.......sm",".bW........m",".bW.......sm",".bw........m",
                ".bw.......sm",".bw........m",".bs......wsm",".bmssssssssm"]
        sprite("saline_bag" if filled else "empty_iv_bag",
               ["."+row for row in [".....bbbb","....bm..mb","..bwwwwwwwwb",".bWssssssssm"]+middle+
                ["..bwwsssssb","...bbbbybb","......byb","......bmb"]],
               {"b":"415365","m":"55778a","i":"22799e","g":"399fc4","G":"86eced","n":"174558"})
