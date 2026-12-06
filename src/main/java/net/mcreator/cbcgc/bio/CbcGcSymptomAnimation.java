package net.mcreator.cbcgc.bio;

/** Shared, testable animation curves: degrees for body/camera, radians for model limbs. */
public final class CbcGcSymptomAnimation {
    public static int introTicks(String id) {
        return switch(id) {case "vomiting"->12; case "unconsciousness"->16; default->0;};
    }
    /** Smoothstep gives a stationary start/end; elapsed comes from server total-minus-remaining. */
    public static float intro(String id,double elapsed) {
        int ticks=introTicks(id);
        if(ticks==0) return 1;
        double t=Math.max(0,Math.min(1,elapsed/ticks));
        return (float)(t*t*(3-2*t));
    }
    public record Pose(float bodyPitch,float bodyRoll,float headPitch,float arm,float leg,float cameraRoll) {
        /** Camera pitch is positive downward; the body renderer's pre-model X rotation has the opposite sign. */
        public float rendererPitch(){return -bodyPitch;}
    }
    public static Pose pose(String id,int level,double elapsed) {
        float pulse=(float)Math.sin(elapsed*1.9),jerk=(float)(Math.sin(elapsed*2.7)*Math.sin(elapsed*.67));
        float intro=intro(id,elapsed);
        return switch(id) {
            case "vomiting" -> new Pose((28+5*pulse)*intro,0,(.55F+.1F*pulse)*intro,-.65F*intro,0,.3F*pulse*intro);
            case "convulsions" -> new Pose(jerk*5,jerk*(3+level),jerk*.25F,pulse*(.25F+level*.05F),-pulse*.25F,jerk*(.6F+level*.25F));
            case "unconsciousness" -> new Pose(0,90*intro,0,.08F*intro,0,0);
            default -> new Pose(0,0,0,0,0,0);
        };
    }
    private CbcGcSymptomAnimation() { }
}
