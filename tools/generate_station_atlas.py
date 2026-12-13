"""Laboratory machines: paint at actual face size. One texel = half a model unit."""
import json
from PIL import Image, ImageDraw
from generate_base_material_assets import ASSETS, write_json


PALETTES = {
    "iron": "343133 494747 626463 777e78 9ea79d c9cec0",
    "aluminum": "3e505e 607786 849daa acc2cf d1e2ea eef7fb",
    "dark": "251f25 323036 424148 535259 68696a 878780",
    "brass": "59332a 86502f af7038 d69a49 efbc65 ffe29a",
    "copper": "572f2c 823f31 ab5539 ca6f4a ec9266 ffb486",
    "oak": "402a20 573821 714b2d 855933 986b40 b48551",
    "glass": "304149 44636a 61878b 87bec7 c9f0ee f3fffb",
    "blue": "172e4a 1c4774 2164a1 308fd2 55c7ef a8f0ff",
    "amber": "732727 9e3b20 d45b19 ff9121 ffc23d fff1a6",
    "red": "542333 802538 ac3543 d64652 fd7361 ffcb98",
    "jade": "0f373c 105758 13746c 1aa38a 51dcac b2ffdb",
    "teal": "243634 2a4d49 32605a 438575 6eac91 a7d5b3",
    "steel": "383a40 545659 727879 98a3a2 bccac6 eceee0",
    "cream": "594a3e 89725e b49777 d3c8a9 eee6cb fffce3",
}
COLORS = {m: ["#"+color for color in shades.split()] for m,shades in PALETTES.items()}


def paint(kind,w,h):
    """Flat surfaces, inlaid details and highlights; never resize a source texture."""
    mat = {"worktop":"oak","case":"aluminum","back":"aluminum","dial":"brass",
           "post":"iron","socket":"dark","panel":"copper","burner":"amber",
           "edge":"oak","carriage":"brass","shaft":"iron"}.get(kind,kind)
    if kind.startswith(("panel_","fluid_","rod_")):mat=kind.split("_")[1]
    c=COLORS[mat]
    im=Image.new("RGB",(w,h),c[3])
    d=ImageDraw.Draw(im)
    def line(x,y,X,Y,col):
        d.line((x,y,X,Y),col)
    def dot(x,y,col):
        d.point((x,y),col)
    def bevel(x,y,X,Y,p):
        d.rectangle((x,y,X,Y),p[3])
        line(x,y,X,y,p[4]);line(x,y,x,Y,p[4])
        line(x,Y,X,Y,p[1]);line(X,y,X,Y,p[2])
        dot(x,y,p[5]);dot(X,Y,p[0])
    def sprite(rows,p):
        assert len(rows)==h and all(len(row)==w for row in rows),(kind,w,h)
        for y,row in enumerate(rows):
            for x,ch in enumerate(row):
                dot(x,y,p[int(ch,16)])
    if kind=="worktop":
        for y in range(h):
            for x in range(w):
                tone=(x//5+y*7+(x//3)*(y//2))%13
                dot(x,y,c[1 if y%8==7 else 4 if y%8==0 else 2 if tone<3 else 4 if tone==9 else 3])
        for x in (0,1,w-2,w-1):
            line(x,0,x,h-1,COLORS["brass"][2 if x in (1,w-1) else 4])
        for x in (0,w-2):
            for y in (0,h-2):
                bevel(x,y,x+1,y+1,COLORS["iron"])
    elif kind=="edge":
        for x in range(w):
            dot(x,0,c[4 if x%9 not in (2,3,4) else 3]);dot(x,1,c[2 if x%11>3 else 1])
        for x in (0,1,w-2,w-1):
            dot(x,0,COLORS["brass"][5 if x%2==0 else 4]);dot(x,1,COLORS["brass"][2])
    elif kind=="case":
        for y,tone in enumerate([1,3,4,3,2,0]):
            line(0,y,w-1,y,c[tone])
        for x in (0,w-4):
            bevel(x,0,x+3,4,c)
            dot(x+1,2,c[0]);dot(x+1,1,c[5])
        for x in (5,22):
            for k in (0,2,4):
                line(x+k,2,x+k,3,c[1]);dot(x+k,4,c[4])
    elif kind=="back":
        bevel(0,0,w-1,h-1,c)
        bevel(1,1,w-2,h-2,COLORS["brass"])
        d.rectangle((2,2,w-3,h-3),COLORS["oak"][2])
        for x in range(4,w-2,4):line(x,2,x,h-3,COLORS["oak"][1])
    elif kind=="socket":
        bevel(0,0,w-1,h-1,c)
        for i,col in enumerate((c[0],COLORS["brass"][3],COLORS["brass"][1],c[0])):
            d.ellipse((1+i,1+i,w-i-2,h-i-2),col)
        for x in (1,w-3):
            for y in (1,h-3):bevel(x,y,x+1,y+1,COLORS["iron"])
    elif kind=="shaft":
        sprite(["12333321","24455542","34211243","35100153",
                "34100153","34211243","24444442","12333321"],c)
    elif kind.startswith("panel"):
        bevel(0,0,w-1,h-1,c)
        for x in (2,w-3):
            dot(x,1,c[5]);dot(x,2,c[1])
        for x in (4,w-8):
            line(x,1,x+3,1,c[2]);line(x,2,x+3,2,c[4])
    elif kind=="dial":
        sprite(["1455541","4677764","5767985","577a974","4677764","2677762","0123210"],
               c+["#5d4034","#fff0cb","#d73326","#ee4232","#493537"])
    elif kind.startswith("rod_"):
        # Telescoping links: axial stripes only, so motion never stretches rivets or end caps.
        for x in range(w):line(x,0,x,h-1,c[4 if x==0 else 2 if x==w-1 else 3])
    elif kind.startswith("fluid_"):
        bevel(0,0,w-1,h-1,c)
        line(1,0,w-2,0,COLORS["glass"][3])
        line(1,1,w-2,1,c[4])
        line(1,1,1,max(1,h//2),COLORS["glass"][5])
        if w>4:dot(2,1,c[5]);dot(w-2,h-2,c[4])
        if h>=9:
            for y in range(2,h-1,2):line(w-2-int(y%4==0),y,w-2,y,c[1])
    elif kind in ("blue","amber") and (w,h)==(8,7):
        sprite(["07577771","56444443","46333332","35333332",
                "23333422","12222221","07788870"],
               c+["#faffff","#86bdc8","#52757f"])
    elif kind=="burner":
        sprite(["24544432","35333342","12222221"],c)
    elif kind=="post":
        for x in range(w):line(x,0,x,h-1,c[4 if x==0 else 2])
        for y in (1,h-2):line(0,y,w-1,y,c[1])
    elif kind=="carriage":
        bevel(0,0,w-1,h-1,c)
        line(1,1,w-2,1,c[1]);line(1,2,w-2,2,COLORS["dark"][1])
        for x in (1,2,w-3,w-2):
            dot(x,1,c[5]);dot(x,2,c[2])
    elif min(w,h)==1:
        for i in range(max(w,h)):
            tone=2 if i==max(w,h)-1 else 5 if i==1 else 4 if i<4 else 3
            dot(0 if w==1 else i,0 if h==1 else i,c[tone])
    elif h==2:
        line(0,0,w-1,0,c[4]);line(0,1,w-1,1,c[1]);dot(0,0,c[5]);dot(w-1,0,c[3])
    elif w==2:
        line(0,0,0,h-1,c[4]);line(1,0,1,h-1,c[2]);dot(0,0,c[5])
    else:
        bevel(0,0,w-1,h-1,c)
        if w>=6 and h>=5:
            line(1,1,w-2,1,c[3]);line(1,h-2,w-2,h-2,c[2])
            dot(1,1,c[4]);dot(w-2,h-2,c[1])
    return im


class Atlas:
    def __init__(self,name):
        self.name=name
        self.surfaces={}

    def box(self,x,y,z,X,Y,Z,mat,**overrides):
        a,b,c=X-x,Y-y,Z-z
        assert min(a,b,c)>0 and all(int(n)==n for n in (a,b,c))
        a,b,c=map(int,(a,b,c))
        faces={}
        for face,(w,h) in (("up",(a,c)),("down",(a,c)),("north",(a,b)),
                           ("south",(a,b)),("west",(c,b)),("east",(c,b))):
            kind=overrides.get(face,mat)
            if kind is None:continue
            faces[face]=self.surfaces.setdefault((kind,w,h),{"texture":"#station"})
        return {"from":[x/2,y/2,z/2],"to":[X/2,Y/2,Z/2],"faces":faces}

    def pack(self,painter=paint,size=128):
        # Shelf pack with duplicated borders for atlas sampling, sharing identical surfaces.
        atlas=Image.new("RGB",(size,size),"#493b34")
        x=y=row=0
        for (kind,w,h),face in sorted(self.surfaces.items(),key=lambda kv:-kv[0][2]):
            if x+w+2>size:
                x=0;y+=row;row=0
            assert y+h+2<=size,(self.name,kind,y)
            patch=painter(kind,w,h)
            for u in range(-1,w+1):
                for v in range(-1,h+1):
                    atlas.putpixel((x+1+u,y+1+v),patch.getpixel((max(0,min(w-1,u)),max(0,min(h-1,v)))))
            face["uv"]=[n*16/size for n in (x+1,y+1,x+1+w,y+1+h)]
            x+=w+2;row=max(row,h+2)
        atlas.save(ASSETS/f"textures/block/{self.name}.png")

    def model(self,path,pieces,particle="create:block/copper_casing",**attrs):
        dest=ASSETS/f"models/{path}.json"
        dest.parent.mkdir(parents=True,exist_ok=True)
        header={"parent":"minecraft:block/block","textures":{"station":"cbc_gc:block/"+self.name,
                "particle":particle},**attrs}
        dest.write_text(json.dumps(header,indent=2)[:-2]+',\n  "elements":[\n    '+
                        ',\n    '.join(map(json.dumps,pieces))+'\n  ]\n}\n',encoding="utf-8")


def station(name="reference_station",accent="copper",slots=4,apparatus=None):
    atlas=Atlas(name)
    box=atlas.box
    def bottle(x,y,z,hue):
        return [box(x-4,y,z-4,x+4,y+7,z+4,hue,up="glass",down="glass"),
                box(x-3,y+7,z-3,x+3,y+8,z+3,"glass"),
                box(x-2,y+8,z-2,x+2,y+9,z+2,"glass"),
                box(x-1,y+9,z-1,x+1,y+12,z+1,"glass"),
                box(x-2,y+12,z-2,x+2,y+13,z+2,"brass")]

    fixed=[box(0,0,0,32,6,32,"case",down="dark",up=None),
           box(0,6,0,32,8,32,"edge",up="worktop",down=None),
           box(8,8,24,24,24,32,"back",south="socket",up="back",down=None),
           box(4,1,-1,28,5,0,accent,north="panel_"+accent,south=None),
           box(12,1,-2,20,5,-1,"brass",south=None),
           box(14,2,-3,18,4,-2,"dark",south=None)]
    for x in ((4,12,20,28) if slots==4 else (4,10,16,22,28)):
        fixed.extend([box(x-3,8,1,x+(3 if slots==4 else 2),9,7,"dark",down=None),
                      box(x-2,9,1,x+2,10,2,"brass",down=None)])
    if apparatus:
        body,moving=apparatus(box)
        fixed.extend(body)
    else:
        fixed.extend([
            box(2,8,12,12,10,22,"dark",down=None),
            box(3,10,13,11,13,21,"burner",up="brass",down=None),
            box(5,13,15,9,14,19,"brass",down=None),box(6,14,16,8,15,18,"dark",down=None),
            box(1,10,20,3,31,22,"post",up=None,down="iron"),
            box(1,31,14,9,32,22,"brass"),*bottle(7,18,17,"blue"),
            box(16,8,10,30,12,24,"carriage",up="iron",down=None),
            box(18,12,14,27,14,22,"iron",down=None),
            box(28,12,20,30,28,22,"brass",down=None),box(26,26,18,28,28,22,"copper"),
            box(11,17,22,18,24,24,"brass",north="dial",south=None)])
        moving=[box(18,14,12,27,15,22,"dark"),*bottle(22,15,17,"amber")]
    shaft=[box(12,12,32,20,20,33,None,south="shaft")]
    # The rotating face stays just clear of the socket.
    shaft[0]["to"][2]=16.01

    atlas.pack()
    model="cbc_gc:block/"+name
    for suffix,pieces in [("",fixed),("/moving",moving),("/item",fixed+moving+shaft)]:
        atlas.model("block/"+name+suffix,pieces)
    if not apparatus:atlas.model("block/"+name+"/shaft",shaft)
    write_json(ASSETS/f"blockstates/{name}.json",{"variants":{
        f"facing={d}":{"model":model,"y":i*90} for i,d in enumerate(["north","east","south","west"])}})
    write_json(ASSETS/f"models/item/{name}.json",{"parent":model+"/item"})


if __name__=="__main__":
    station()
