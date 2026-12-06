package net.mcreator.cbcgc.client;

/** Logical pixels only. Item geometry is deliberately independent of density. */
public record UiDensityProfile(int outerPadding,int panelPadding,int panelGap,int headerHeight,
        int buttonHeight,int buttonPadding,int rowHeight,int sectionSpacing,int iconSize,
        int labelSpacing,int tooltipSpacing,boolean compactLabels,int preferredPanelWidth) {
    public static UiDensityProfile of(UiDensityMode mode) {
        return switch(mode) {
            case COMFORTABLE -> new UiDensityProfile(10,10,8,30,24,10,16,10,16,8,8,false,290);
            case NORMAL,AUTO -> new UiDensityProfile(6,6,5,24,20,6,13,6,16,5,5,false,210);
            case COMPACT -> new UiDensityProfile(3,4,3,20,18,4,11,3,16,3,3,true,170);
        };
    }
}
