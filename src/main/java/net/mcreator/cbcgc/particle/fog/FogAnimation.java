package net.mcreator.cbcgc.particle.fog;

/** Allocation-free decorative animation; not a fluid/gas simulation. */
public final class FogAnimation {
    public static final int VARIANTS=4, MAX_LIFETIME=120;
    private FogAnimation() {}
    public static float smooth(float value) {
        float x=Math.max(0,Math.min(1,value));
        return x*x*(3-2*x);
    }
    public static float opacity(float age,float lifetime,float phase) {
        float t=age/lifetime;
        if(t<=0 || t>=1)return 0;
        return smooth(t/.32F)*smooth((1-t)/.40F);
    }
    public static float scale(float age,float lifetime,float phase) {
        return .98F+.04F*smooth(age/lifetime)+.012F*(float)Math.sin(age*.018F+phase);
    }
    public static float distanceFade(double distance,double limit) {
        return smooth((float)((distance-.15)/.9))*smooth((float)((limit-distance)/12));
    }
    public static double lod(double distance,FogQuality quality) {
        double t=Math.min(1,Math.max(0,distance/quality.distance));
        return distance>=quality.distance?0:1-.82*t*t;
    }
}
