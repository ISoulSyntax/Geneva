package net.mcreator.cbcgc.particle.fog;

/** Rendering budgets only; deliberately has no Minecraft/server dependencies. */
public enum FogQuality {
    LOW(768,36,48,4), MEDIUM(1536,72,80,4), HIGH(3072,144,112,6), ULTRA(6144,240,128,8);
    public final int particles, birthsPerTick, distance, layers;
    FogQuality(int particles,int birthsPerTick,int distance,int layers) {
        this.particles=particles;this.birthsPerTick=birthsPerTick;this.distance=distance;this.layers=layers;
    }
}
