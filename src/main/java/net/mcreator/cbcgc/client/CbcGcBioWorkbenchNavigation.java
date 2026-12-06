package net.mcreator.cbcgc.client;

/** Positions the unscaled container within, or across, a smaller viewport. */
public final class CbcGcBioWorkbenchNavigation {
    public static int clampOrigin(int origin, int viewport, int content) {
        if (viewport >= content) return (viewport - content) / 2;
        return Math.max(viewport - content, Math.min(0, origin));
    }

    public static int focusOrigin(int target, int viewport, int content) {
        return clampOrigin(viewport / 2 - target, viewport, content);
    }

    private CbcGcBioWorkbenchNavigation() { }
}
