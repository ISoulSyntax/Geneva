package net.mcreator.cbcgc.client.ui;

/** Purely visual interpolation and contacts for workspace items. Connections are a separate graph. */
public final class UiWorkspaceMotion {
    private final UiItemMotion[] items;
    private final double[] tilt,lift;

    public UiWorkspaceMotion(double[] x,double[] y) {
        if(x.length!=y.length)throw new IllegalArgumentException("Mismatched positions");
        items=new UiItemMotion[x.length];
        tilt=new double[x.length];lift=new double[x.length];
        for(int i=0;i<x.length;i++)items[i]=new UiItemMotion(x[i],y[i],0);
    }

    public UiItemMotion item(int i){return items[i];}
    public double lift(int i){return lift[i];}
    public void drag(int i,double dx){tilt[i]=Math.max(-8,Math.min(8,dx*.8));}
    public void updateColliding(double[] x,double[] y,boolean[] present,int dragging,double seconds) {
        updateColliding(x,y,present,dragging,seconds,UiWorkspaceCollisions.SPACING,UiWorkspaceCollisions.SPACING);
    }
    public void updateColliding(double[] x,double[] y,boolean[] present,int dragging,double seconds,
            double contactWidth,double contactHeight) {
        UiWorkspaceCollisions.resolve(x,y,present,dragging,contactWidth,contactHeight);
        update(x,y,present,dragging,seconds);
        double[] visualX=new double[items.length],visualY=new double[items.length];
        for(int i=0;i<items.length;i++){visualX[i]=items[i].x();visualY[i]=items[i].y();}
        UiWorkspaceCollisions.resolve(visualX,visualY,present,dragging,contactWidth,contactHeight);
        for(int i=0;i<items.length;i++)if(present[i])items[i].contactPosition(visualX[i],visualY[i]);
    }

    public void update(double[] x,double[] y,boolean[] present,int dragging,double seconds) {
        boolean[] held=new boolean[items.length];
        if(dragging>=0)held[dragging]=true;
        update(x,y,present,held,seconds);
    }
    public void update(double[] x,double[] y,boolean[] present,boolean[] held,double seconds) {
        double dt=Math.max(0,Math.min(.05,seconds));
        for(int i=0;i<items.length;i++) {
            items[i].update(x[i],y[i],tilt[i],dt);
            tilt[i]*=Math.exp(-8*dt);
            lift[i]+=((held[i]?1:0)-lift[i])*(1-Math.exp(-10*dt));
        }
    }
}
