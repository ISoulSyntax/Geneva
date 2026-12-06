package net.mcreator.cbcgc.client;

/**
 * Layout geometry in Minecraft logical GUI pixels. This is independent of the
 * container's server-side inventory and never changes item or block state.
 */
public final class CbcGcBioWorkbenchLayout {
    public enum Mode { WIDE, COMPACT, MINIMAL }

    public record Rect(int x,int y,int width,int height) {
        public Rect {
            if(width<0 || height<0)throw new IllegalArgumentException("Negative size");
        }
        public int right(){return x+width;}
        public int bottom(){return y+height;}
        public boolean contains(double mx,double my){return mx>=x && mx<right() && my>=y && my<bottom();}
    }

    public record Layout(Mode mode,Rect header,Rect structure,Rect workspace,
                         Rect information,Rect inventory) { }

    public record Point(int x,int y) { }

    /** Inventory slots in menu order: three rows, then hotbar. */
    public static Point playerSlot(Layout layout,int index) {
        if(index<0 || index>=36)throw new IllegalArgumentException("Invalid player slot");
        return bounds(layout).playerSlots().get(index);
    }

    /** Four tubes, two kits and output; the rectangles are 16 by 16 pixels. */
    public static Point operationSlot(Layout layout,int index) {
        if(index<0 || index>=7)throw new IllegalArgumentException("Invalid operation slot");
        return bounds(layout).operationSlots().get(index);
    }

    /** Chassis slots are horizontal in compact mode and vertical otherwise. */
    public static Point chassisSlot(Layout layout,int index) {
        if(index<0 || index>=4)throw new IllegalArgumentException("Invalid chassis slot");
        return bounds(layout).chassisSlots().get(index);
    }

    public static Layout calculate(int width,int height) {
        return ResponsiveLayoutEngine.calculate(width,height).panels();
    }

    private static ResponsiveLayoutEngine.LayoutBounds bounds(Layout layout) {
        return ResponsiveLayoutEngine.calculate(layout.header().right()+6,layout.inventory().bottom()+6);
    }

    private CbcGcBioWorkbenchLayout() { }
}
