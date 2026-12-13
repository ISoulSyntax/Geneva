package net.mcreator.cbcgc.particle.fog;

/**
 * Fixed-size expiry wheel: no particle references, maps, queues or per-tick allocations.
 * Early removals conservatively keep a lease until expiry. Long pauses/world changes reset it.
 */
public final class FogBudget {
    private final int[] expiry=new int[256];
    private long clock=Long.MIN_VALUE;
    private int alive,births;
    public void reset() {
        java.util.Arrays.fill(expiry,0);alive=0;births=0;clock=Long.MIN_VALUE;
    }
    public void advance(long now) {
        if(clock==now)return;
        if(clock==Long.MIN_VALUE || now<clock || now-clock>=expiry.length) {
            reset();clock=now;return;
        }
        while(clock<now) { clock++;int slot=(int)(clock&255);alive-=expiry[slot];expiry[slot]=0; }
        births=0;
    }
    public boolean admit(long now,int lifetime,FogQuality quality) {
        advance(now);
        if(lifetime<1 || lifetime>FogAnimation.MAX_LIFETIME)throw new IllegalArgumentException("Fog lifetime");
        if(alive>=quality.particles || births>=quality.birthsPerTick)return false;
        expiry[(int)((now+lifetime+1)&255)]++;alive++;births++;return true;
    }
    public int activeLeases() { return alive; }
}
