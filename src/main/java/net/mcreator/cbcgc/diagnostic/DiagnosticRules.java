package net.mcreator.cbcgc.diagnostic;

/** Game observations, not clinical measurements or diagnoses. No disease progression is changed here. */
public final class DiagnosticRules {
    public static final int THERMOMETER=0,STETHOSCOPE=1,HAMMER=2,MEASURE_TICKS=120*20;
    public static boolean validKind(int kind){return kind>=0 && kind<=2;}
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
