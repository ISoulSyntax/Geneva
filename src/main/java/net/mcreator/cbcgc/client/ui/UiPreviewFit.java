package net.mcreator.cbcgc.client.ui;

/** Automatic framing only for the decorative model, never for the screen/UI. */
public final class UiPreviewFit {
    public record Extents(double x,double y,double z) { }
    public static Extents extents(String body,String details) {
        return extents(body,"double_layer",details);
    }
    public static Extents extents(String body,String outer,String details) {
        return UiPreviewGeometry.mesh(body.isEmpty()?"dsdna":"",body,outer,details).extents();
    }
    public static double scale(int width,int height,String body,String details,double pitchDegrees) {
        return scale(width,height,body,"double_layer",details,pitchDegrees);
    }
    public static double scale(int width,int height,String body,String outer,String details,double pitchDegrees) {
        var e=extents(body,outer,details);
        double radius=Math.hypot(e.x(),e.z()),pitch=Math.toRadians(pitchDegrees);
        // A yaw-independent envelope prevents the model breathing as it rotates.
        double halfHeight=Math.abs(Math.cos(pitch))*e.y()+Math.abs(Math.sin(pitch))*radius;
        // Keep the requested smaller bullet visible even with automatic fitting;
        // shrinking only its mesh would otherwise be cancelled by this fit.
        double occupancy=body.equals("bullet")?.84*.82:.84;
        return occupancy*Math.min(Math.max(1,width-4)/(2*radius),Math.max(1,height-4)/(2*halfHeight));
    }
    private UiPreviewFit(){ }
}
