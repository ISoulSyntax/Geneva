package net.mcreator.cbcgc.diagnostic;

/** Fictional units, not copies/ml or a biological model. Does not drive symptoms or treatment. */
public final class MolecularLoadRules {
    public static final int MAX_UNITS=100_000;
    public static int units(long age,long incubation,long latency,long active) {
        age=Math.max(0,age);incubation=Math.max(0,incubation);latency=Math.max(0,latency);active=Math.max(1,active);
        if(age<incubation)return (int)Math.round(100+9900*(age/(double)Math.max(1,incubation)));
        long afterIncubation=age-incubation;
        if(afterIncubation<latency)return 10_000;
        double progress=Math.min(1,(afterIncubation-latency)/(double)active);
        if(progress>=1)return 0;
        return Math.max(1,Math.min(MAX_UNITS,(int)Math.round(10_000*(1-progress)+90_000*Math.sin(Math.PI*progress))));
    }
    private MolecularLoadRules(){}
}
