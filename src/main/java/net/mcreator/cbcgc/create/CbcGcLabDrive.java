package net.mcreator.cbcgc.create;

import net.minecraft.network.chat.Component;
import java.util.Locale;
import java.util.List;

/** Create multiplies impact by absolute shaft RPM, including when a machine is idle. */
public enum CbcGcLabDrive {
    EXTRACTOR(8), MEDICAL(4), REFERENCE(4), MOLECULAR(8), IMMUNE(12), WORKBENCH(12);

    public static final int RATED_RPM=256;
    public final int impact;
    CbcGcLabDrive(int impact){this.impact=impact;}

    public static double rate(float speed) {
        return Math.min(1,Math.abs(speed)/(double)RATED_RPM);
    }

    // One signed short on the menu wire: hundredths of an RPM, negative on overload.
    public static int signal(float speed,boolean overloaded) {
        if(overloaded)return -1;
        if(speed==0)return 0;
        return Math.clamp(Math.round(Math.abs(speed)*100),1,Short.MAX_VALUE);
    }

    public static String time(int remaining,int signal,boolean working) {
        if(remaining<=0)return "0:00";
        if(working && signal<=0)return "–:––";
        double rpm=signal>0?Math.min(RATED_RPM,signal/100d):RATED_RPM;
        long seconds=(long)Math.ceil(remaining*RATED_RPM/(20*rpm));
        return String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
    }

    public List<Component> details(int signal) {
        var speed=Math.max(0,signal)/100d;
        var state=signal<=0?Component.translatable(signal<0?"goggles.cbc_gc.filter_basin.overstress":"lab.cbc_gc.power"):
                Component.translatable("lab.cbc_gc.shaft",number(speed),number(impact*speed));
        return List.of(state,Component.translatable("lab.cbc_gc.rated",impact,RATED_RPM));
    }
    private static String number(double value) {
        return value==(int)value?Integer.toString((int)value):String.format(Locale.ROOT,"%.2f",value);
    }
}
