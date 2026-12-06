package net.mcreator.cbcgc.bio;

/** Host controller contract. No genome field: future bacteria/fungi/prions supply their own profiles. */
public record CbcGcHostResponseProfile(CbcGcPathogenType type,double replication,int persistence,
                                      double recognition,double immuneResponse,int rapidOnset,int slowProgression,
                                      long initialRestMillis,long cyclicPhaseMillis) {
    public CbcGcHostResponseProfile(CbcGcPathogenType type,double replication,int persistence,
                                    double recognition,double immuneResponse,int rapidOnset,int slowProgression) {
        this(type,replication,persistence,recognition,immuneResponse,rapidOnset,slowProgression,0,0);
    }
    public CbcGcHostResponseProfile {
        if(type==null || !Double.isFinite(replication) || replication<=0
                || !Double.isFinite(recognition) || recognition<0 || !Double.isFinite(immuneResponse) || immuneResponse<=0
                || initialRestMillis<0 || initialRestMillis>10*60*60_000L || cyclicPhaseMillis<0 || cyclicPhaseMillis>90*60_000L)
            throw new IllegalArgumentException("Invalid host response profile");
    }
    public double resistance() {return CbcGcProgressionRules.resistance(replication,persistence);}
}
