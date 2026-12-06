package net.mcreator.cbcgc.client.ui;

/** A self-contained client-only interaction demo. It has no item or game data. */
public final class UiDemoWorkspace {
    private final double[] x={.22,.50,.76},y={.35,.65,.32};
    private final UiItemMotion[] motion={
            new UiItemMotion(.22,.35,0),new UiItemMotion(.50,.65,0),new UiItemMotion(.76,.32,0)};
    private final double[][] linkOpacity=new double[3][3];
    private final double[] tilt=new double[3],lift=new double[3];
    private int dragging=-1;

    public int size(){return x.length;}
    public double x(int i){return x[i];}
    public double y(int i){return y[i];}
    public UiItemMotion visual(int i){return motion[i];}
    public int dragging(){return dragging;}
    public double lift(int i){return lift[i];}
    public double linkOpacity(int a,int b){return linkOpacity[Math.min(a,b)][Math.max(a,b)];}
    public boolean connected(int a,int b) {
        double dx=x[a]-x[b],dy=y[a]-y[b];
        return dx*dx+dy*dy<.16;
    }
    public boolean begin(int index) {
        if(index<0 || index>=x.length)return false;
        dragging=index;return true;
    }
    public void drag(double nx,double ny) {
        if(dragging<0)return;
        tilt[dragging]=Math.max(-8,Math.min(8,(nx-x[dragging])*100));
        x[dragging]=Math.max(.08,Math.min(.92,nx));
        y[dragging]=Math.max(.12,Math.min(.88,ny));
    }
    public void release(){dragging=-1;}
    public void update(double seconds) {
        double dt=Math.max(0,Math.min(.05,seconds));
        for(int i=0;i<x.length;i++) {
            motion[i].update(x[i],y[i],tilt[i],dt);
            tilt[i]*=Math.exp(-8*dt);
            lift[i]+=((i==dragging?1:0)-lift[i])*(1-Math.exp(-10*dt));
        }
        double step=1-Math.exp(-7*dt);
        for(int i=0;i<x.length;i++)for(int j=i+1;j<x.length;j++) {
            double target=connected(i,j)?1:0;
            linkOpacity[i][j]+=(target-linkOpacity[i][j])*step;
        }
    }
}
