package net.mcreator.cbcgc.diagnostic;

/** Game observations, not clinical measurements or diagnoses. No disease progression is changed here. */
public final class DiagnosticRules {
    public static final int THERMOMETER=0,STETHOSCOPE=1,HAMMER=2,MEASURE_TICKS=120*20;
    public static boolean validKind(int kind){return kind>=0 && kind<=2;}
    /** Three observations may coexist; no automatic diagnosis is encoded. */
    public static int breathingObservation(int cough,int respiratory) {
        return (cough>0?1:0)|(respiratory>0?2:0)|(respiratory>=4?4:0);
    }
    /** Short smooth crossfade, independent of the audio clip's breathing cycle. */
    public static float listeningGain(int ticks) {
        float t=Math.max(0,Math.min(8,ticks))/8F;
        return t*t*(3-2*t);
    }
    public static boolean dislodgesThermometer(boolean seated,boolean sprinting,boolean jumping,boolean climbing) {
        return !seated && (sprinting || jumping || climbing);
    }
    /** Compatibility name: motion now drops the instrument; only landing breaks it. */
    public static boolean breaksThermometer(boolean seated,boolean sprinting,boolean jumping,boolean climbing) {
        return dislodgesThermometer(seated,sprinting,jumping,climbing);
    }
    public static double approachTemperature(double current,double target) {
        return current+(target-current)*.08;
    }
    public static String worldTime(long time) {
        long safe=Math.max(0,time),clock=(safe%24000+6000)%24000;
        return (safe/24000+1)+" · "+String.format(java.util.Locale.ROOT,"%02d:%02d",clock/1000,(clock%1000)*60/1000);
    }
    private DiagnosticRules(){}
}
