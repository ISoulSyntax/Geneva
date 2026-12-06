package net.mcreator.cbcgc.bio;

/** Pure online schedule: one initial rest, then optional equal active/rest windows. Intervals are [start,end). */
public final class CbcGcRestCycles {
    public static boolean resting(long age,long origin,long initialRest,long cyclePhase) {
        if(age<origin)return false;
        long elapsed=age-origin;
        if(elapsed<initialRest)return true;
        return cyclePhase>0 && (elapsed-initialRest)%(2*cyclePhase)>=cyclePhase;
    }
    public static long activeBefore(long age,long origin,long initialRest,long cyclePhase) {
        if(age<=origin)return 0;
        long afterRest=Math.max(0,age-origin-initialRest);
        if(cyclePhase==0)return afterRest;
        return (afterRest/(2*cyclePhase))*cyclePhase+Math.min(afterRest%(2*cyclePhase),cyclePhase);
    }
    public static long activeBetween(long from,long to,long origin,long initialRest,long cyclePhase) {
        if(to<from)throw new IllegalArgumentException("Online clock cannot go backwards");
        return activeBefore(to,origin,initialRest,cyclePhase)-activeBefore(from,origin,initialRest,cyclePhase);
    }
    public static long restBetween(long from,long to,long origin,long initialRest,long cyclePhase) {
        long scheduled=Math.max(0,to-origin)-Math.max(0,from-origin);
        return scheduled-activeBetween(from,to,origin,initialRest,cyclePhase);
    }
    /** Weaken work rate, not acquired code or ability to eventually clear an infection. */
    public static double immuneWork(long millis,long restMillis) {return millis-.5*restMillis;}
    private CbcGcRestCycles() {}
}
