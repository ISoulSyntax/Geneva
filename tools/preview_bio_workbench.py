"""Render the bioworkbench model with its actual atlas coordinates."""
import json
import math
from PIL import Image
from generate_base_material_assets import ROOT, ASSETS

OUT = ROOT / 'tools/preview'
M = ASSETS / "models/block/bio_lab"


def add(a,b): return [a[i]+b[i] for i in range(3)]
def sub(a,b): return [a[i]-b[i] for i in range(3)]
def dot(a,b): return sum(a[i]*b[i] for i in range(3))
def cross(a,b): return [a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]]
def norm(a):
    n=math.sqrt(dot(a,a)); return [v/n for v in a]
def lerp(a,b,t): return [a[i]*(1-t)+b[i]*t for i in range(3)]
def smooth(t): t=max(0,min(1,t)); return t*t*(3-2*t)


FACES = {
    'north': ([(1,1,0),(0,1,0),(0,0,0),(1,0,0)],(0,0,-1)),
    'south': ([(0,1,1),(1,1,1),(1,0,1),(0,0,1)],(0,0,1)),
    'west': ([(0,1,0),(0,1,1),(0,0,1),(0,0,0)],(-1,0,0)),
    'east': ([(1,1,1),(1,1,0),(1,0,0),(1,0,1)],(1,0,0)),
    'up': ([(0,1,0),(0,1,1),(1,1,1),(1,1,0)],(0,1,0)),
    'down': ([(0,0,1),(0,0,0),(1,0,0),(1,0,1)],(0,-1,0))}


def scene(progress):
    quads=[]
    def emit(elements, transform=lambda p:p, tint=(255,255,255)):
        for e in elements:
            for face, data in e['faces'].items():
                keys,normal=FACES[face]
                pts=[transform([e['to'][i] if k[i] else e['from'][i] for i in range(3)]) for k in keys]
                # Нормаль из трансформации точки направления не требует матрицы.
                o=transform([0,0,0]); n=norm(sub(transform(normal),o))
                quads.append((pts,n,data['uv'],tint))
    def part(name,at=(0,0,0),scale=(1,1,1),angle=0,tint=(255,255,255)):
        data=json.loads((M/(name+'.json')).read_text(encoding='utf-8'))
        c,s=math.cos(math.radians(angle)),math.sin(math.radians(angle))
        def trans(p):
            x,y,z=[p[i]*scale[i] for i in range(3)]
            return add([x*c-y*s,x*s+y*c,z],at)
        emit(data['elements'],trans,tint)
    def beam(a,b):
        d=sub(b,a); length=math.sqrt(dot(d,d)); y=norm(d)
        x=norm(cross(y,[0,0,1])); z=cross(x,y)
        data=json.loads((M/'beam.json').read_text(encoding='utf-8'))
        emit(data['elements'],lambda p:add(a,[x[i]*p[0]+y[i]*p[1]*length/16+z[i]*p[2] for i in range(3)]))
    def liquid(at,size,color): part('liquid',at,size,tint=tuple((color>>k)&255 for k in (16,8,0)))
    cz=8
    part("body")
    part('shaft',(8,8,15.51))
    stage=min(2.9999,progress*3); current=int(stage); local=stage-current
    colors=[0x55CFE2,0xE5AC43,0xCE64B5]
    spread=5.7
    for i in range(3):
        t=local if i==current and progress>0 else -1
        reach=0 if t<0 else smooth(min(t/.25,(1-t)/.22))
        tilt=0 if t<0 else smooth(min((t-.23)/.12,(.88-t)/.12))
        shoulder=[8-spread if i==0 else 8+spread if i==1 else 8,23 if i<2 else 33.5,cz+(3.2 if i<2 else 6.4)]
        rest=[8-spread+1.5 if i==0 else 8+spread-1.5 if i==1 else 8,28 if i<2 else 30.5,cz-2]
        mouth=lerp(rest,[8,27,cz],reach)
        elbow=add(lerp(shoulder,mouth,.5),[-.7 if i==0 else .7 if i==1 else 0,3,0])
        beam([shoulder[0],16,shoulder[2]],shoulder); beam(shoulder,elbow); beam(elbow,mouth)
        for p in (shoulder,elbow,mouth): part('joint',p)
        angle=(-1 if i==1 else 1)*145*tilt
        part('grip',mouth,angle=angle)
        if .38<t<.72: liquid([mouth[0],(mouth[1]+24.5)/2,mouth[2]],[.18,mouth[1]-24.5,.18],colors[i])
    return quads


def render(progress,path):
    size=820
    eye=norm([1.15,.7,-1.5]); right=norm(cross([0,1,0],eye)); up=cross(eye,right)
    atlas=Image.open(ASSETS/"textures/block/bio_workbench.png").convert("RGB")
    qs=scene(progress)
    coords=[(dot(p,right),-dot(p,up)) for pts,_,_,_ in qs for p in pts]
    minx,maxx=min(p[0] for p in coords),max(p[0] for p in coords)
    miny,maxy=min(p[1] for p in coords),max(p[1] for p in coords)
    scale=(size-60)/max(maxx-minx,maxy-miny)
    ox=(size-(maxx-minx)*scale)/2; oy=(size-(maxy-miny)*scale)/2
    buf=[(28,33,34,255)]*(size*size); depth=[-1e9]*(size*size)
    for pts,normal,name,tint in qs:
        if dot(normal,eye)<=0: continue
        screen=[((dot(p,right)-minx)*scale+ox,(-dot(p,up)-miny)*scale+oy,dot(p,eye)) for p in pts]
        shade=.60+.40*max(0,dot(normal,norm([-.3,1,-.5])))
        left,top,u_end,bottom=[int(q*atlas.width/16) for q in name]
        w,h=u_end-left,bottom-top; uv=[(0,0),(1,0),(1,1),(0,1)]
        for ids in ((0,1,2),(0,2,3)):
            a,b,c=[screen[i] for i in ids]
            area=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1])
            if abs(area)<1e-6: continue
            for y in range(max(0,int(min(a[1],b[1],c[1]))),min(size,int(max(a[1],b[1],c[1]))+1)):
                for x in range(max(0,int(min(a[0],b[0],c[0]))),min(size,int(max(a[0],b[0],c[0]))+1)):
                    px,py=x+.5,y+.5
                    wa=((b[0]-px)*(c[1]-py)-(c[0]-px)*(b[1]-py))/area
                    wb=((c[0]-px)*(a[1]-py)-(a[0]-px)*(c[1]-py))/area
                    wc=1-wa-wb
                    if min(wa,wb,wc)<0: continue
                    z=wa*a[2]+wb*b[2]+wc*c[2]; idx=y*size+x
                    if z<depth[idx]-.001: continue
                    weights=(wa,wb,wc)
                    u=sum(weights[j]*uv[ids[j]][0] for j in range(3))
                    v=sum(weights[j]*uv[ids[j]][1] for j in range(3))
                    tx,ty=min(w-1,int(u*w)),min(h-1,int(v*h))
                    rgb=atlas.getpixel((left+tx,top+ty))
                    buf[idx]=tuple(min(255,int(rgb[i]*shade*tint[i]/255)) for i in range(3))+(255,)
                    depth[idx]=z
    im=Image.new("RGBA",(size,size))
    im.putdata(buf)
    im.save(path)


if __name__=='__main__':
    OUT.mkdir(exist_ok=True)
    for name,progress in [("idle",0),("pour",.5)]:
        render(progress,OUT/f"bio_lab_compact_{name}.png")
