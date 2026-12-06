package net.mcreator.cbcgc.menu;

/** Pure contact constraints in canonical workspace coordinates, independent of camera and FPS. */
public class WorkspaceCollisions {
    // 32px item + rotation/lift allowance and a small visible gap.
    public static final double SPACING=42,MIN_X=298,MAX_X=624,MIN_Y=86,MAX_Y=348;

    public static void resolve(double[] x,double[] y,boolean[] present,int dragging) {
        resolve(x,y,present,dragging,SPACING,SPACING);
    }
    public static void resolve(double[] x,double[] y,boolean[] present,int dragging,double spacingX,double spacingY) {
        if(!Double.isFinite(spacingX) || !Double.isFinite(spacingY) || spacingX<=0 || spacingY<=0)
            throw new IllegalArgumentException("Invalid contact size");
        if(x.length!=y.length || x.length!=present.length)throw new IllegalArgumentException("Mismatched positions");
        for(int i=0;i<x.length;i++)if(present[i]) {
            x[i]=clamp(Double.isFinite(x[i])?x[i]:MIN_X,MIN_X,MAX_X);
            y[i]=clamp(Double.isFinite(y[i])?y[i]:MIN_Y,MIN_Y,MAX_Y);
        }
        for(int pass=0;pass<48;pass++) {
            boolean contact=false;
            for(int i=0;i<x.length;i++)if(present[i])for(int j=i+1;j<x.length;j++)if(present[j]) {
                double dx=x[j]-x[i],dy=y[j]-y[i];
                double px=spacingX-Math.abs(dx),py=spacingY-Math.abs(dy);
                if(px<=1e-6 || py<=1e-6)continue;
                contact=true;
                double relativeX=px/spacingX,relativeY=py/spacingY;
                boolean horizontal=relativeX<relativeY || (Math.abs(relativeX-relativeY)<1e-6 && (i+j)%2==0);
                if(horizontal) {
                    if(!separate(x,i,j,dx,px,MIN_X,MAX_X,dragging))
                        separate(y,i,j,dy,py,MIN_Y,MAX_Y,dragging);
                } else if(!separate(y,i,j,dy,py,MIN_Y,MAX_Y,dragging))
                    separate(x,i,j,dx,px,MIN_X,MAX_X,dragging);
            }
            if(!contact)return;
        }
        // Old saves may have every module stacked in a corner. A bounded,
        // deterministic nearest-cell recovery prevents endless shaking there.
        if(overlaps(x,y,present,spacingX,spacingY))recover(x,y,present,dragging,spacingX,spacingY);
    }
    private static boolean separate(double[] positions,int i,int j,double delta,double penetration,
            double min,double max,int dragging) {
        double sign=delta<0?-1:1;
        double roomI=sign>0?positions[i]-min:max-positions[i];
        double roomJ=sign>0?max-positions[j]:positions[j]-min;
        if(roomI+roomJ<penetration-1e-6)return false;
        double moveI=i==dragging?0:j==dragging?penetration:penetration/2;
        moveI=clamp(moveI,Math.max(0,penetration-roomJ),Math.min(penetration,roomI));
        positions[i]-=sign*moveI;
        positions[j]+=sign*(penetration-moveI);
        return true;
    }
    public static boolean overlaps(double[] x,double[] y,boolean[] present) {
        return overlaps(x,y,present,SPACING,SPACING);
    }
    public static boolean overlaps(double[] x,double[] y,boolean[] present,double spacingX,double spacingY) {
        for(int i=0;i<x.length;i++)if(present[i])for(int j=i+1;j<x.length;j++)if(present[j])
            if(Math.abs(x[i]-x[j])<spacingX-1e-5 && Math.abs(y[i]-y[j])<spacingY-1e-5)return true;
        return false;
    }
    private static void recover(double[] x,double[] y,boolean[] present,int dragging,double spacingX,double spacingY) {
        int cols=1+(int)((MAX_X-MIN_X)/spacingX),rows=1+(int)((MAX_Y-MIN_Y)/spacingY);
        boolean[] occupied=new boolean[cols*rows];
        for(int order=-1;order<x.length;order++) {
            int i=order<0?dragging:order;
            if(i<0 || i>=x.length || !present[i] || (order>=0 && i==dragging))continue;
            int best=-1;double distance=Double.POSITIVE_INFINITY;
            for(int cell=0;cell<occupied.length;cell++)if(!occupied[cell]) {
                double cx=MIN_X+(MAX_X-MIN_X-(cols-1)*spacingX)/2+(cell%cols)*spacingX;
                double cy=MIN_Y+(MAX_Y-MIN_Y-(rows-1)*spacingY)/2+(cell/cols)*spacingY;
                double d=Math.pow((x[i]-cx)/spacingX,2)+Math.pow((y[i]-cy)/spacingY,2);
                if(d<distance){distance=d;best=cell;}
            }
            if(best<0)return; // Physical capacity, never discard an item.
            occupied[best]=true;
            x[i]=MIN_X+(MAX_X-MIN_X-(cols-1)*spacingX)/2+(best%cols)*spacingX;
            y[i]=MIN_Y+(MAX_Y-MIN_Y-(rows-1)*spacingY)/2+(best/cols)*spacingY;
        }
    }
    private static double clamp(double value,double min,double max){return Math.max(min,Math.min(max,value));}
    protected WorkspaceCollisions(){ }
}
