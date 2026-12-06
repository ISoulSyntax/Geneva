package net.mcreator.cbcgc.client.ui;

/** Pure geometry shared by rendering clients; coordinates remain fractional. */
public final class UiItemGeometry {
    public static boolean contains(double mouseX,double mouseY,double centerX,double centerY,
                                   double width,double height,double scale,double angleDegrees) {
        if(width<=0 || height<=0 || scale<=0 || !Double.isFinite(scale))return false;
        double radians=Math.toRadians(-angleDegrees);
        double dx=mouseX-centerX,dy=mouseY-centerY;
        double localX=(dx*Math.cos(radians)-dy*Math.sin(radians))/scale;
        double localY=(dx*Math.sin(radians)+dy*Math.cos(radians))/scale;
        return Math.abs(localX)<=width/2 && Math.abs(localY)<=height/2;
    }

    private UiItemGeometry() { }
}
