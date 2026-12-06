package net.mcreator.cbcgc.client.ui;

/** Separate front/back shell opacity so transparent rear facets do not obscure a polyhedron's silhouette. */
public final class UiPreviewSurfaceStyle {
    public static int color(UiPreviewGeometry.Face face,double facing,boolean faceted) {
        int color=face.color();
        if(face.layer()==UiPreviewGeometry.Layer.ENVELOPE) {
            double rim=Math.pow(1-Math.min(1,Math.abs(facing)),2);
            double front=Math.max(0,Math.min(1,(facing+.12)/.24));
            front=front*front*(3-2*front);
            int alpha=(int)Math.round((color>>>24)*(.55+.45*front)*(.78+.85*rim));
            return (color&0xffffff)|(Math.min(120,alpha)<<24);
        }
        if(!faceted)return color;
        double front=Math.max(0,Math.min(1,(facing+.12)/.24));
        front=front*front*(3-2*front);
        if(face.layer()==UiPreviewGeometry.Layer.CAPSID)
            return (color&0xffffff)|((int)Math.round(24+140*front)<<24);
        return color;
    }
    private UiPreviewSurfaceStyle(){ }
}
