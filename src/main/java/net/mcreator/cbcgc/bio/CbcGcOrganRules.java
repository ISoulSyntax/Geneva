package net.mcreator.cbcgc.bio;

/** Fictional reversible game model, not human physiology. No direct damage or attribute penalties. */
public final class CbcGcOrganRules {
    public enum System {
        RESPIRATORY("respiratory"),NERVOUS("nervous"),CIRCULATORY("circulatory"),
        DIGESTIVE("digestive"),LIVER("liver"),KIDNEYS("kidneys");
        public final String id;
        System(String id){this.id=id;}
        public static System find(String id) {
            for(var system:values())if(system.id.equals(id))return system;
            return null;
        }
    }
    public static final long MINUTE=60_000L;
    public static final long DISRUPTION_RISE=20*MINUTE,DISRUPTION_RECOVERY=10*MINUTE;
    public static final long DAMAGE_RISE=6*60*MINUTE,DAMAGE_RECOVERY=12*60*MINUTE;
    public record State(double disruption,double damage) {
        public static final State HEALTHY=new State(0,0);
        public State {if(!valid(disruption) || !valid(damage))throw new IllegalArgumentException("Invalid organ state");}
        public double function(){return (1-disruption)*(1-damage);}
        public boolean healthy(){return disruption==0 && damage==0;}
    }
    public record Pressure(double functional,double damaging) {
        public static final Pressure NONE=new Pressure(0,0);
        public Pressure {if(!valid(functional) || !valid(damaging))throw new IllegalArgumentException("Invalid organ pressure");}
    }
    /** Bounded linear approach to current functional demand; slow injury and independent reversible repair. */
    public static State step(State state,Pressure pressure,long millis) {
        return step(state,pressure,millis,1,0);
    }
    public static State step(State state,Pressure pressure,long millis,double recovery,double overload) {
        if(millis<0 || millis>1000)throw new IllegalArgumentException("Bounded online step required");
        if(!valid(overload) || !Double.isFinite(recovery) || recovery<0 || recovery>16)
            throw new IllegalArgumentException("Invalid recovery or overload");
        if(millis==0)return state;
        double target=clamp(pressure.functional()+overload),current=state.disruption();
        double disruption=current<target?Math.min(target,current+millis/(double)DISRUPTION_RISE+overload*millis/MINUTE)
                :Math.max(target,current-recovery*millis/DISRUPTION_RECOVERY);
        double damage=state.damage();
        if(pressure.damaging()>0 || overload>0)
            damage=clamp(damage+pressure.damaging()*millis/DAMAGE_RISE+overload*millis/(20*MINUTE));
        else damage=Math.max(0,damage-recovery*millis/DAMAGE_RECOVERY);
        return new State(disruption,damage);
    }
    public static double clamp(double value){return Math.max(0,Math.min(1,value));}
    private static boolean valid(double value){return Double.isFinite(value) && value>=0 && value<=1;}
    private CbcGcOrganRules() {}
}
