package net.mcreator.cbcgc.bio;

import net.minecraft.util.Mth;

/** Только визуальное смешение, не рецепт химической реакции и не реальная жидкость. */
public final class CbcGcBioMixture {
    public record Mixture(int color, float amount, float fill) { }

    public static float poured(float progress,int arm) {
        return Mth.clamp((progress*3-arm-.38F)/.34F,0,1);
    }

    public static Mixture at(float progress, int[] colors, float[] volumes) {
        float total=0, amount=0;
        float[] mixed=new float[3];
        for(int i=0;i<3;i++) {
            float volume=Math.max(0,volumes[i]);
            total+=volume;
            float received=volume*poured(progress,i);
            float[] pigment=toRyb(colors[i]);
            for(int c=0;c<3;c++) mixed[c]+=pigment[c]*received;
            amount+=received;
        }
        if(amount<=0) return new Mixture(0,0,0);
        for(int c=0;c<3;c++) mixed[c]/=amount;
        return new Mixture(toRgb(mixed),amount,total<=0 ? 0 : amount/total);
    }

    // RYB даёт привычное смешение красителей: жёлтый+синий → зелёный,
    // красный+синий → фиолетовый, а не аддитивное смешение света на экране.
    private static float[] toRyb(int color) {
        float r=((color>>16)&255)/255F, g=((color>>8)&255)/255F, b=(color&255)/255F;
        float white=Math.min(r,Math.min(g,b));
        r-=white; g-=white; b-=white;
        float max=Math.max(r,Math.max(g,b));
        float y=Math.min(r,g);
        r-=y; g-=y;
        if(b>0 && g>0) { b*=.5F; g*=.5F; }
        y+=g; b+=g;
        float n=Math.max(r,Math.max(y,b));
        if(n>0) { float scale=max/n; r*=scale; y*=scale; b*=scale; }
        return new float[]{r+white,y+white,b+white};
    }

    private static int toRgb(float[] ryb) {
        float r=ryb[0], y=ryb[1], b=ryb[2];
        float white=Math.min(r,Math.min(y,b));
        r-=white; y-=white; b-=white;
        float max=Math.max(r,Math.max(y,b));
        float g=Math.min(y,b);
        y-=g; b-=g;
        if(b>0 && g>0) { b*=2; g*=2; }
        r+=y; g+=y;
        float n=Math.max(r,Math.max(g,b));
        if(n>0) { float scale=max/n; r*=scale; g*=scale; b*=scale; }
        return 0xFF000000 | channel(r+white)<<16 | channel(g+white)<<8 | channel(b+white);
    }

    private static int channel(float v) { return Math.round(Mth.clamp(v,0,1)*255); }
    private CbcGcBioMixture() { }
}
