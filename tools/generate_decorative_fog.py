"""Original deterministic 64px fog. No input images, external resources or reference bytes."""
import json
import math
import random
import re
from pathlib import Path
from generate_vapor_palette import write_png

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/"src/main/resources/assets/cbc_gc"


def shape(variant):
    rng=random.Random(63191+variant*1129)
    phases=[rng.uniform(0,math.tau) for _ in range(6)]
    grids=[[[rng.random() for _ in range(n+1)] for _ in range(n+1)] for n in (4,8,16)]

    def noise(u,v,grid):
        n=len(grid)-1
        x=max(0,min(n-.0001,u*n));y=max(0,min(n-.0001,v*n))
        ix=int(x);iy=int(y);fx=x-ix;fy=y-iy
        fx=fx*fx*(3-2*fx);fy=fy*fy*(3-2*fy)
        a=grid[iy][ix]*(1-fx)+grid[iy][ix+1]*fx
        b=grid[iy+1][ix]*(1-fx)+grid[iy+1][ix+1]*fx
        return a*(1-fy)+b*fy

    pixels=bytearray()
    for y in range(64):
        for x in range(64):
            u=(x-31.5)/28;v=(y-31.5)/28
            # A broad torn veil, not a radial gaussian puff. Independent warped
            # upper/lower edges leave long wisps and no bright circular centre.
            nu=(x+7*math.sin(v*2.7+phases[2]))/64
            nv=(y+6*math.cos(u*2.2+phases[3]))/64
            coarse=noise(nu,nv,grids[0])
            medium=noise(nu,nv,grids[1])
            fine=noise(nu,nv,grids[2])
            upper=.62+.24*noise(nu,.18,grids[1])
            lower=.62+.24*noise(nu,.82,grids[1])
            bend=.15*math.sin(u*2.9+phases[0])+.12*(coarse-.5)
            vertical=(upper-(v-bend)) if v>bend else (lower+(v-bend))
            def smooth(t):
                t=max(0,min(1,t))
                return t*t*(3-2*t)
            side=.93+.07*(medium-.5)
            envelope=smooth(vertical/.32)*smooth((side-abs(u))/.48)
            # Continuous low-density body plus multiscale filaments, not holes
            # cut between independent little lobes.
            filament=1-abs(2*medium-1)
            grain=.40*coarse+.40*medium+.20*fine
            density=.35+.33*coarse+.22*filament+.10*fine
            alpha=round(190*envelope*density)
            if min(x,y,63-x,63-y)<3:alpha=0
            shade=round(194+grain*49)
            pixels.extend((shade,shade,shade,alpha))
    return pixels


def generate():
    colors=re.findall(r"0x([0-9A-F]{6})",(ROOT/"src/main/java/net/mcreator/cbcgc/particle/CbcGcVaporPalette.java").read_text())
    bases=[shape(i) for i in range(4)]
    dest=ASSETS/"textures/particle/fog";dest.mkdir(parents=True,exist_ok=True)
    for i,base in enumerate(bases):write_png(dest/f"mist_{i}.png",64,64,base)
    names=[]
    for color in colors:
        rgb=bytes.fromhex(color)
        for i,base in enumerate(bases):
            pixels=bytearray(base)
            for p in range(0,len(pixels),4):
                # Slight per-form shade variation is baked, not a glowing vertex tint.
                for channel in range(3):pixels[p+channel]=round(base[p+channel]*rgb[channel]/255)
            name=f"fog/mist_{color.lower()}_{i}"
            write_png(ASSETS/f"textures/particle/{name}.png",64,64,pixels)
            names.append("cbc_gc:"+name)
    (ASSETS/"particles/experimental_fog.json").write_text(json.dumps({"textures":names},indent=2)+"\n")
    print(f"Generated 4 original fog masks and {len(names)} palette sprites; no third-party image inputs.")


if __name__=="__main__":generate()
