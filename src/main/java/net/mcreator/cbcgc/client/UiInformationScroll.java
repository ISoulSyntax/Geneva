package net.mcreator.cbcgc.client;

/** Pure scrolling rules shared by layout diagnostics, input and rendering. */
public final class UiInformationScroll {
    public static int maxOffset(int lines,int visible){return Math.max(0,lines-Math.max(1,visible));}
    public static int clamp(int offset,int lines,int visible){return Math.max(0,Math.min(offset,maxOffset(lines,visible)));}
    private UiInformationScroll(){ }
}
