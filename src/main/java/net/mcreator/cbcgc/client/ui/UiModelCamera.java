package net.mcreator.cbcgc.client.ui;

/** View-only camera, independent of the displayed model's underlying data. */
public final class UiModelCamera {
    private float yaw,pitch,zoom=1;
    public float yaw(){return yaw;}
    public float pitch(){return pitch;}
    public float zoom(){return zoom;}
    public void rotate(double dx,double dy) {
        if(!Double.isFinite(dx) || !Double.isFinite(dy))return;
        yaw=(float)((yaw+dx*.7)%360);
        pitch=(float)Math.max(-55,Math.min(55,pitch+dy*.7));
    }
    public void zoom(double factor) {
        if(Double.isFinite(factor) && factor>0)zoom=(float)Math.max(.6,Math.min(1.5,zoom*factor));
    }
    public void reset(){yaw=0;pitch=0;zoom=1;}
}
