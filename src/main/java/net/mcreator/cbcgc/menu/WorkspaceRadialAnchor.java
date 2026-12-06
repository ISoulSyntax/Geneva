package net.mcreator.cbcgc.menu;

/** A smoothly target-tracking point constrained to the icon's rotated hexagonal perimeter. */
public class WorkspaceRadialAnchor {
    public record Point(double x,double y) { }
    private double angle;
    public WorkspaceRadialAnchor(double angle){this.angle=angle;}
    public double angle(){return angle;}
    public static double shortestDelta(double from,double to){return Math.atan2(Math.sin(to-from),Math.cos(to-from));}
    public void track(double target,double seconds) {
        double step=1-Math.exp(-12*Math.max(0,Math.min(.1,seconds)));
        angle+=shortestDelta(angle,target)*step;
        // Keep bounded without changing the displayed point at the angle seam.
        angle=Math.atan2(Math.sin(angle),Math.cos(angle));
    }
    public Point point(double cx,double cy,double radius,double rotation) {
        double local=angle-rotation,dx=Math.cos(local),dy=Math.sin(local);
        double distance=Double.POSITIVE_INFINITY;
        // Point-up regular hexagon, matching module icon silhouettes.
        for(int edge=0;edge<6;edge++) {
            double a=-Math.PI/2+edge*Math.PI/3,b=a+Math.PI/3;
            double ax=Math.cos(a),ay=Math.sin(a),ex=Math.cos(b)-ax,ey=Math.sin(b)-ay;
            double cross=dx*ey-dy*ex;
            if(Math.abs(cross)<1e-10)continue;
            double t=(ax*ey-ay*ex)/cross,u=(ax*dy-ay*dx)/cross;
            if(t>=0 && u>=-1e-8 && u<=1+1e-8)distance=Math.min(distance,t);
        }
        if(!Double.isFinite(distance))distance=1;
        return new Point(cx+Math.cos(angle)*radius*distance,cy+Math.sin(angle)*radius*distance);
    }
}
