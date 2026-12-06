package net.mcreator.cbcgc.weapon;

/** Численность/размер частиц независимо от FPS; общий профиль для проверок и клиента. */
public final class CbcGcFlameVisualProfile {
    public static final float SIZE_MULTIPLIER=.5F;
    public static int flameCount(double density) { return 2*Math.max(5,(int)(22*density)); }
    public static int smokeCount(double density) { return 2*Math.max(1,(int)(2*density)); }
    public static int emberCount(double density) { return 2*(int)(6*density); }
    public static int emissiveBlockLight(int ambient) { return (ambient & 0xFF0000) | 0xF0; }
    public static double spread(double along,double length) {
        // Узкая напорная струя у сопла → расширение рваного факела к концу.
        return .012+length*.065*along*along*along;
    }
    private CbcGcFlameVisualProfile() { }
}
