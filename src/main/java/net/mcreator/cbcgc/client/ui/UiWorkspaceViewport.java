package net.mcreator.cbcgc.client.ui;

/** Client-only camera in normalized workspace coordinates. */
public final class UiWorkspaceViewport {
    private double zoom=1,offsetX,offsetY;
    public double zoom(){return zoom;}
    public double screenX(double world){return (world-.5)*zoom+.5+offsetX;}
    public double screenY(double world){return (world-.5)*zoom+.5+offsetY;}
    public double worldX(double screen){return (screen-.5-offsetX)/zoom+.5;}
    public double worldY(double screen){return (screen-.5-offsetY)/zoom+.5;}
    public void zoomAt(double screenX,double screenY,double factor) {
        if(!Double.isFinite(factor) || factor<=0)return;
        double wx=worldX(screenX),wy=worldY(screenY);
        zoom=Math.max(.65,Math.min(2.5,zoom*factor));
        offsetX=screenX-.5-(wx-.5)*zoom;
        offsetY=screenY-.5-(wy-.5)*zoom;
    }
    public void pan(double dx,double dy) {
        if(!Double.isFinite(dx) || !Double.isFinite(dy))return;
        offsetX=Math.max(-2,Math.min(2,offsetX+dx));
        offsetY=Math.max(-2,Math.min(2,offsetY+dy));
    }
    public void reset(){zoom=1;offsetX=0;offsetY=0;}
}
