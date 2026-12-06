package net.mcreator.cbcgc.client;

/** Stateless visual math: never touches UV processing, LIT or item data. */
public final class CbcGcUvLampVisuals {
    public static final long FLICKER_MILLIS=60_000;
    public static float brightness(long remaining,long now,long seed) {
        if(remaining<=0)return 0;
        if(remaining>FLICKER_MILLIS)return 1;
        long phase=Math.floorMod(now+seed,4700);
        float age=1-remaining/(float)FLICKER_MILLIS;
        // Two short shallow dips, separated by several seconds; no full blackouts/strobing.
        if(phase<110 || phase>=340 && phase<420)return .78F-.18F*age;
        return 1;
    }
    private CbcGcUvLampVisuals() { }
}
