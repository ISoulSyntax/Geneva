package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.Rect;

/** Reversible popup reveal; rows keep the same hit rectangles as the renderer. */
public final class UiSettingsPopup {
    private boolean open;
    private double from;
    private long changed;
    public void setOpen(boolean value,long now){from=progress(now);open=value;changed=now;}
    public boolean open(){return open;}
    public double progress(long now) {
        double t=Math.min(1,Math.max(0,(now-changed)/200.0));t=t*t*(3-2*t);
        return from+((open?1:0)-from)*t;
    }
    public Rect bounds(int width,int height,long now) {
        int w=Math.min(296,width-12),h=Math.min(226,height-12);
        return new Rect(width-w-6,6+(int)Math.round((1-progress(now))*-12),w,h);
    }
    public Rect row(Rect bounds,int index) {
        return new Rect(bounds.x()+8,bounds.y()+24+index*19,bounds.width()-16,18);
    }
    public int hit(int width,int height,long now,double x,double y) {
        if(!open)return -1;
        var bounds=bounds(width,height,now);
        for(int i=0;i<10;i++)if(row(bounds,i).contains(x,y))return i;
        return -1;
    }
}
