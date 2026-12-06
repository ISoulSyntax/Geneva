package net.mcreator.cbcgc.client;

import java.util.Locale;
import java.util.UUID;

/** Pure layout calculations shared by drawing and hit testing. */
public final class CbcGcJournalLayout {
    public record Point(double x,double y) { }
    public static Point toSheet(double x,double y,double left,double top,double scale,
            double angle,double width,double height) {
        double dx=x-left-width*scale/2,dy=y-top-height*scale/2;
        double a=Math.toRadians(-angle);
        return new Point((dx*Math.cos(a)-dy*Math.sin(a))/scale+width/2,
                (dx*Math.sin(a)+dy*Math.cos(a))/scale+height/2);
    }
    public static float scaleFor(int width,int height,int bookWidth,int bookHeight) {
        if(width<1 || height<1 || bookWidth<1 || bookHeight<1)throw new IllegalArgumentException("Invalid viewport");
        return Math.min(1f,Math.min((float)width/bookWidth,(float)height/bookHeight));
    }
    public static String compact(UUID id) {
        String code=id.toString().replace("-","").toUpperCase(Locale.ROOT);
        return code.substring(0,4)+" "+code.substring(4,8)+" "+code.substring(8,12)+"…";
    }
    private CbcGcJournalLayout() { }
}
