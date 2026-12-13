package net.mcreator.cbcgc.bio;

/** Approved fictional gameplay consequences, separate from the reversible organ model. */
public final class CbcGcOrganEffectRules {
    public static int tier(double function,int previous) {
        if(!Double.isFinite(function))return 0;
        function=CbcGcOrganRules.clamp(function);previous=Math.max(0,Math.min(3,previous));
        int raw=function>=.75?0:function>=.5?1:function>=.25?2:3;
        if(raw>=previous)return raw;
        // Two percentage points of recovery hysteresis, no delayed worsening.
        int result=previous;
        while(result>raw && function>=switch(result){case 3->.27;case 2->.52;default->.77;})result--;
        return result;
    }
    public static int sprintSeconds(int tier){return switch(tier){case 1->10;case 2->6;case 3->2;default->0;};}
    public static int restSeconds(int tier){return switch(tier){case 1->6;case 2->10;case 3->14;default->0;};}
    public static double jumpCost(int tier){return switch(tier){case 1->.1;case 2->.15;case 3->.2;default->0;};}
    public static double unlockAt(int tier){return switch(tier){case 1->.25;case 2->.35;case 3->.4;default->0;};}
    public static double exhaustionSlowdown(int tier){return switch(tier){case 1->.2;case 2->.35;case 3->.5;default->0;};}
    public static double inertiaSeconds(int tier){return switch(tier){case 1->.1;case 2->.25;case 3->.45;default->0;};}
    public static double healthMultiplier(int tier){return switch(tier){case 1->.9;case 2->.7;case 3->.5;default->1;};}
    public static double regeneration(int tier){return switch(tier){case 1->.8;case 2->.5;case 3->.25;default->1;};}
    public static double nutrition(int tier){return switch(tier){case 1->.9;case 2->.75;case 3->.5;default->1;};}
    public static double clearance(int tier){return switch(tier){case 1->.8;case 2->.5;case 3->.2;default->1;};}
    public static int bleedExtraSeconds(int liver){return switch(liver){case 1->1;case 2->3;case 3->5;default->0;};}
    public static double traumaBleedChance(int liver){return switch(liver){case 1->.1;case 2->.25;case 3->.45;default->0;};}
    public static double miningSpeed(int liver){return switch(liver){case 1->.9;case 2->.75;case 3->.55;default->1;};}
    public static double movementSpeed(int kidneys){return switch(kidneys){case 1->.95;case 2->.88;case 3->.78;default->1;};}
    public static double kidneyRegeneration(int kidneys){return switch(kidneys){case 1->.75;case 2->.4;case 3->.1;default->1;};}
    public record Stamina(double value,boolean locked,int delayTicks) {
        public Stamina(double value,boolean locked){this(value,locked,0);}
    }
    public static Stamina stamina(double value,boolean locked,int tier,boolean sprint,int ticks) {
        return stamina(value,locked,0,tier,sprint,false,false,ticks);
    }
    public static Stamina stamina(double value,boolean locked,int delay,int tier,boolean sprint,boolean moving,boolean jump,int ticks) {
        if(ticks<0 || ticks>20)throw new IllegalArgumentException("Bounded stamina step required");
        if(tier==0)return new Stamina(1,false);
        value=Double.isFinite(value)?CbcGcOrganRules.clamp(value):1;
        delay=Math.max(0,Math.min(10,delay));
        if(locked && value>=unlockAt(tier)-1e-10)locked=false;
        if(jump){value=Math.max(0,value-jumpCost(tier));delay=10;}
        if(sprint && !locked){value=Math.max(0,value-ticks/(20.0*sprintSeconds(tier)));delay=10;}
        else {
            int recovery=Math.max(0,ticks-delay);delay=Math.max(0,delay-ticks);
            value=Math.min(1,value+recovery/(20.0*restSeconds(tier)*(moving?2:1)));
        }
        if(value<=1e-10){value=0;locked=true;}
        if(locked && value>=unlockAt(tier)-1e-10)locked=false;
        return new Stamina(value,locked,delay);
    }
    /** Test presets hit the middle of all three effect bands, plus healthy and full injury. */
    public static CbcGcOrganRules.State preset(int preset) {
        return new CbcGcOrganRules.State(0,switch(preset){case 0->0;case 1->.375;case 2->.625;case 3->.875;case 4->1;
            default->throw new IllegalArgumentException("Unknown organ preset");});
    }
    public record Meal(int nutrition,double remainder) {}
    public static Meal meal(int nutrition,double multiplier,double remainder,boolean full) {
        if(nutrition<0 || !Double.isFinite(multiplier) || multiplier<0 || multiplier>1)throw new IllegalArgumentException("Invalid meal");
        remainder=Double.isFinite(remainder)?Math.max(0,Math.min(Math.nextDown(1.0),remainder)):0;
        double total=nutrition*multiplier+remainder;
        int whole=(int)Math.floor(total+1e-9);
        return new Meal(whole,full?0:Math.max(0,total-whole));
    }
    private CbcGcOrganEffectRules() {}
}
