package net.mcreator.cbcgc.client.ui;

import net.minecraft.client.gui.GuiGraphics;

/** Quadratic decorative connections, with no gameplay or inventory state. */
public final class UiConnectionRenderer {
    public static double point(double start,double control,double end,double t) {
        double u=1-t;
        return u*u*start+2*u*t*control+t*t*end;
    }
    public static void draw(GuiGraphics g,double x0,double y0,double x1,double y1,
                            double sag,int color) {
        draw(g,x0,y0,x1,y1,sag,color,2);
    }
    public static double strokeWidth(double moduleScale) {
        return Double.isFinite(moduleScale)?2*Math.max(0,moduleScale):0;
    }
    public static void draw(GuiGraphics g,double x0,double y0,double x1,double y1,
                            double sag,int color,double thickness) {
        if(!Double.isFinite(thickness) || thickness<=0)return;
        double cx=(x0+x1)*.5,cy=(y0+y1)*.5+sag;
        double ax=x0,ay=y0;
        // Continuous, fractionally positioned strips instead of fixed 2x2 GUI-pixel stamps.
        // Pose scaling preserves widths below one logical pixel (important at GUI Scale 4).
        for(int i=1;i<=60;i++) {
            double t=i/60.0;
            double bx=point(x0,cx,x1,t),by=point(y0,cy,y1,t),dx=bx-ax,dy=by-ay;
            double length=Math.hypot(dx,dy);
            if(length>1e-8) {
                g.pose().pushPose();
                g.pose().translate((ax+bx)*.5,(ay+by)*.5,0);
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float)Math.atan2(dy,dx)));
                g.pose().scale((float)((length+thickness*.05)/2),(float)(thickness/2),1);
                g.fill(-1,-1,1,1,color);
                g.pose().popPose();
            }
            ax=bx;ay=by;
        }
    }
    public static double distance(double px,double py,double x0,double y0,double x1,double y1,double sag) {
        double best=Double.POSITIVE_INFINITY,ax=x0,ay=y0;
        for(int i=1;i<=60;i++) {
            double t=i/60.0,bx=point(x0,(x0+x1)*.5,x1,t),by=point(y0,(y0+y1)*.5+sag,y1,t);
            double dx=bx-ax,dy=by-ay,length=dx*dx+dy*dy;
            double u=length<1e-10?0:Math.max(0,Math.min(1,((px-ax)*dx+(py-ay)*dy)/length));
            best=Math.min(best,Math.hypot(px-ax-u*dx,py-ay-u*dy));ax=bx;ay=by;
        }
        return best;
    }
    private UiConnectionRenderer() { }
}
