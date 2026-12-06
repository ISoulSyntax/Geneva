package net.mcreator.cbcgc.bio;

/** Fictional game balance only. All durations are accumulated online time, never wall-clock catch-up. */
public final class CbcGcProgressionRules {
    public static final long MINUTE=60_000L;
    public static final long LEARN_MILLIS=3*60*MINUTE;
    public static final long MEMORY_HALF_LIFE=15*60*MINUTE;
    public static final int DEATH_GRACE_TICKS=15*60*20;
    public static final long RECOVERY_MILLIS=10*MINUTE;
    public static double clamp(double n) {return Math.max(0,Math.min(1,n));}
    public static double learning(double strength,long onlineMillis,int innatePercent,double recognition) {
        return clamp(strength+onlineMillis/(double)LEARN_MILLIS*(innatePercent<20?.25:1)*Math.max(0,recognition));
    }
    public static double decay(double strength,long onlineMillis) {
        return strength*Math.pow(.5,onlineMillis/(double)MEMORY_HALF_LIFE);
    }
    public static double afterDeath(double strength) {return clamp(strength)*.55;}
    public static double resistance(double replication,int persistence) {
        return clamp(.35+.15*Math.max(.1,Math.min(2,replication))+.03*Math.max(0,Math.min(5,persistence)));
    }
    public static double clearanceStep(double work,double millis,double response,double resistance) {
        double advantage=response-resistance;
        if(advantage<=0)return Math.max(0,work-millis/(30.0*MINUTE));
        double duration=(30-15*clamp(advantage/.5))*MINUTE;
        return clamp(work+millis/duration);
    }
    public static long delay(long seed,int index,int severity,int rapid) {
        long mixed=mix(seed+index*0x9E3779B97F4A7C15L);
        double minutes=3+4*Math.max(0,Math.min(2,severity))+Math.floorMod(mixed,240001)/60000.0;
        return Math.round(Math.round(minutes*MINUTE)*(1-.1*Math.max(0,Math.min(5,rapid))));
    }
    public static long rise(long seed,int index,int slow) {
        return Math.round((40*MINUTE+Math.floorMod(mix(seed-index*31L),40*MINUTE+1))*(1+.15*Math.max(0,Math.min(5,slow))));
    }
    private static long mix(long x) {x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;x=(x^(x>>>27))*0x94D049BB133111EBL;return x^(x>>>31);}
    public static double expression(long activeAge,long delay,long rise,double protection) {
        double t=clamp((activeAge-delay)/(double)Math.max(1,Math.round(rise*(1+.75*clamp(protection)))));
        return t*t*(3-2*t)*(1-clamp(protection));
    }
    public static int level(double raw,int previous,int maximum) {
        int next=previous;
        while(next<maximum && raw>=next+.65)next++;
        while(next>0 && raw<next-.65)next--;
        return Math.max(0,Math.min(maximum,next));
    }
    private CbcGcProgressionRules() {}
}
