package net.mcreator.cbcgc.bio;

import net.minecraft.util.RandomSource;

/** Loss rolls are conditional on failure, independent for every installed item. */
public enum CbcGcBioQuality {
    BASIC(100), PURIFIED(50), PRECISION(20);
    private final int lossPercent;
    CbcGcBioQuality(int lossPercent) { this.lossPercent = lossPercent; }
    public int lossPercent() { return lossPercent; }
    public boolean loses(RandomSource random) { return random.nextInt(100) < lossPercent; }
    public static int upgradeChance(int currentLevel) {
        return switch (currentLevel) { case 1 -> 90; case 2 -> 70; case 3 -> 50; case 4 -> 30; default -> 0; };
    }
}
