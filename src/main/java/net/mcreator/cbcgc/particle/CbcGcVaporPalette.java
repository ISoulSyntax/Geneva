package net.mcreator.cbcgc.particle;

/** Texture colours, not vertex tints: avoids shader-pack "glowing coloured particles" detection. */
public final class CbcGcVaporPalette {
    // Ordered identically to vapor.json. Generate textures with generate_vapor_palette.py.
    private static final int[] COLORS={
            0x8CD1E8,0xA3A3A3,0xB6D9E9,0xBCE3DC,0xBDD0E2,0xC0C4DE,
            0xCCD0C9,0xD0D5E2,0xD1CBDF,0xD2C0E8,0xE1BECD,0xE2BDC0,
            0xE2CFC7,0xEDD2C0,0xEDE8C0,0xEDE9CA,0xEFE1BA,0xF3E8C2,
            0xF5D5AA,0xF9F7F2,0xFFBB97,0xFFEBB2
    };
    public static int size() { return COLORS.length; }
    public static int color(int index) { return COLORS[index]; }
    public static int nearest(int rgb) {
        int best=0, distance=Integer.MAX_VALUE;
        for(int i=0;i<COLORS.length;i++) {
            int color=COLORS[i];
            int r=((rgb>>16)&255)-((color>>16)&255), g=((rgb>>8)&255)-((color>>8)&255), b=(rgb&255)-(color&255);
            int d=r*r+g*g+b*b;
            if(d<distance) { best=i; distance=d; }
        }
        return best;
    }
    private CbcGcVaporPalette() { }
}
