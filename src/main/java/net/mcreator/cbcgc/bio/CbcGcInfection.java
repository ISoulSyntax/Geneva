package net.mcreator.cbcgc.bio;

import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Immutable host-local online course. Absolute timestamps are audit metadata, never progression clocks. */
public record CbcGcInfection(UUID strainId,CbcGcPathogenBlueprint blueprint,
                            long firstInfectedAt,long phaseStartedAt,long lastObservedAt,
                            long incubationMillis,long latencyMillis,long activeMillis,
                            int onlineTicksUntilCheck,int deathsWhileInfected,
                            long onlineAgeMillis,long symptomSeed,double burden,double clearance,
                            long recoveryMillis,List<Integer> symptomLevels,
                            long scheduleStartedAtAge,long symptomAgeMillis) {
    public static final int VERSION=6;
    public static final int CHECK_INTERVAL_TICKS=3*60*20;
    /** Source compatibility for older fixtures/integrations: only the already-observed age is migrated. */
    public CbcGcInfection(UUID id,CbcGcPathogenBlueprint blueprint,long first,long started,long observed,
                         long incubation,long latency,long active,int check,int deaths) {
        this(id,blueprint,first,started,observed,incubation,latency,active,check,deaths,
                Math.max(0,observed-started),id.getMostSignificantBits()^first,.25,0,-1,List.of());
    }
    /** v4 source compatibility: keep developed symptoms, begin the newly connected schedule only once. */
    public CbcGcInfection(UUID id,CbcGcPathogenBlueprint blueprint,long first,long started,long observed,
                         long incubation,long latency,long active,int check,int deaths,
                         long age,long seed,double burden,double clearance,long recovery,List<Integer> levels) {
        this(id,blueprint,first,started,observed,incubation,latency,active,check,deaths,age,seed,burden,clearance,recovery,levels,
                Math.max(incubation+latency,age),Math.max(0,age-incubation-latency));
    }
    public CbcGcInfection {
        symptomLevels=List.copyOf(symptomLevels);
        if(strainId==null || blueprint==null || firstInfectedAt<0 || phaseStartedAt<firstInfectedAt
                || lastObservedAt<phaseStartedAt || lastObservedAt>Long.MAX_VALUE-CbcGcDiseaseCourse.MAX_MILLIS
                || incubationMillis<0 || latencyMillis<0 || activeMillis<1
                || incubationMillis>CbcGcDiseaseCourse.MAX_MILLIS || latencyMillis>CbcGcDiseaseCourse.MAX_MILLIS
                || activeMillis>CbcGcDiseaseCourse.MAX_MILLIS || onlineAgeMillis<0
                || scheduleStartedAtAge<incubationMillis+latencyMillis
                || scheduleStartedAtAge>Math.max(onlineAgeMillis,incubationMillis+latencyMillis)
                || symptomAgeMillis<0 || symptomAgeMillis>Math.max(0,onlineAgeMillis-incubationMillis-latencyMillis)
                || onlineTicksUntilCheck<1 || onlineTicksUntilCheck>CHECK_INTERVAL_TICKS || deathsWhileInfected<0
                || !Double.isFinite(burden) || burden<0 || burden>1 || !Double.isFinite(clearance) || clearance<0 || clearance>1
                || recoveryMillis< -1 || recoveryMillis>CbcGcProgressionRules.RECOVERY_MILLIS
                || (!symptomLevels.isEmpty() && symptomLevels.size()!=CbcGcSymptomModules.ALL.size())
                || symptomLevels.stream().anyMatch(n->n<0 || n>5))throw new IllegalArgumentException("Invalid infection");
    }
    public static CbcGcInfection create(UUID strain,CbcGcPathogenBlueprint blueprint,long now) {
        var stats=blueprint.stats();
        return new CbcGcInfection(strain,blueprint,now,now,now,stats.incubationMinutes()*60_000L,
                CbcGcProgressionModules.calculate(blueprint.levels()).latencyMinutes()*60_000L,
                Math.min(CbcGcDiseaseCourse.MAX_MILLIS,Math.round(CbcGcDiseaseCourse.BASE_ACTIVE_MILLIS*stats.diseaseDurationMultiplier())),
                CHECK_INTERVAL_TICKS,0,0,UUID.randomUUID().getLeastSignificantBits(),.25,0,-1,List.of());
    }
    public boolean cleared() {return recoveryMillis>=0;}
    public int molecularUnits() {return cleared()?0:(int)Math.round(burden*100000);}
    public long effectiveNow(long now) {return lastObservedAt;}
    public long ageMillis(long now) {return onlineAgeMillis;}
    public long activeAge() {return symptomAgeMillis;}
    public boolean resting() {
        return !cleared() && CbcGcRestCycles.resting(onlineAgeMillis,scheduleStartedAtAge,
                blueprint.hostResponse().initialRestMillis(),blueprint.hostResponse().cyclicPhaseMillis());
    }
    private long activeBetween(long from,long to) {
        return CbcGcRestCycles.activeBetween(from,to,scheduleStartedAtAge,
                blueprint.hostResponse().initialRestMillis(),blueprint.hostResponse().cyclicPhaseMillis());
    }
    public double immuneActivityRatio(long millis) {
        if(millis<=0)return resting()?.5:1;
        long end=onlineAgeMillis>Long.MAX_VALUE-millis?Long.MAX_VALUE:onlineAgeMillis+millis;
        long rest=cleared()?0:CbcGcRestCycles.restBetween(onlineAgeMillis,end,scheduleStartedAtAge,
                blueprint.hostResponse().initialRestMillis(),blueprint.hostResponse().cyclicPhaseMillis());
        return CbcGcRestCycles.immuneWork(millis,rest)/millis;
    }
    public CbcGcDiseaseCourse.Snapshot snapshot(long now) {
        var phase=recoveryMillis==0?CbcGcDiseaseCourse.Phase.FINISHED
                :onlineAgeMillis<incubationMillis?CbcGcDiseaseCourse.Phase.INCUBATION
                :onlineAgeMillis<incubationMillis+latencyMillis?CbcGcDiseaseCourse.Phase.LATENT
                :resting()?CbcGcDiseaseCourse.Phase.DORMANT:CbcGcDiseaseCourse.Phase.ACTIVE;
        return new CbcGcDiseaseCourse.Snapshot(phase,Math.min(1,activeAge()/(double)Math.max(1,activeMillis)));
    }
    public int symptomLevel(String id,double protection) {
        int index=-1;
        for(int i=0;i<CbcGcSymptomModules.ALL.size();i++)if(CbcGcSymptomModules.ALL.get(i).id().equals(id)){index=i;break;}
        if(index<0 || resting())return 0;
        if(!symptomLevels.isEmpty())return symptomLevels.get(index);
        return CbcGcProgressionRules.level(rawLevel(index,protection),0,blueprint.level(id));
    }
    private double rawLevel(int index,double protection) {
        var symptom=CbcGcSymptomModules.ALL.get(index);
        if(onlineAgeMillis<incubationMillis+latencyMillis || recoveryMillis==0)return 0;
        long delay=CbcGcProgressionRules.delay(symptomSeed,index,symptom.severity().ordinal(),blueprint.hostResponse().rapidOnset());
        long rise=CbcGcProgressionRules.rise(symptomSeed,index,blueprint.hostResponse().slowProgression());
        if(activeAge()<=delay || protection>=1 || blueprint.level(symptom.id())==0)return 0;
        double progress=CbcGcProgressionRules.expression(activeAge(),delay,rise,protection)/(1-protection);
        // Existing level I is the first manifestation; a level-I module must not wait another 40–80 minutes.
        return (1+(blueprint.level(symptom.id())-1)*progress)*(1-protection);
    }
    public double symptomFrequency(String id,double protection) {
        int index=-1;
        for(int i=0;i<CbcGcSymptomModules.ALL.size();i++)if(CbcGcSymptomModules.ALL.get(i).id().equals(id)){index=i;break;}
        if(index<0 || resting() || cleared() && recoveryMillis==0 || protection>=1)return 0;
        long delay=CbcGcProgressionRules.delay(symptomSeed,index,CbcGcSymptomModules.ALL.get(index).severity().ordinal(),blueprint.hostResponse().rapidOnset());
        if(activeAge()<=delay)return 0;
        double progress=CbcGcProgressionRules.expression(activeAge(),delay,
                CbcGcProgressionRules.rise(symptomSeed,index,blueprint.hostResponse().slowProgression()),protection)/(1-protection);
        return (.2+.8*progress)*(1-.9*protection)*(cleared()?recoveryMillis/(double)CbcGcProgressionRules.RECOVERY_MILLIS:1);
    }
    public record Advance(CbcGcInfection state,CbcGcDiseaseCourse.Snapshot snapshot,boolean checkDue) {}
    public Advance advance(long now,int onlineTicks) {return advance(now,onlineTicks,0);}
    public Advance advance(long now,int onlineTicks,double protection) {
        return advance(now,onlineTicks,protection,false);
    }
    double effectiveResistance(boolean suppressed) {
        return blueprint.hostResponse().resistance()*(suppressed?.35:1);
    }
    Advance advance(long now,int onlineTicks,double protection,boolean suppressed) {
        if(onlineTicks<0 || onlineTicks>20)throw new IllegalArgumentException("Bounded online tick step required");
        long millis=onlineTicks*50L;
        long age=onlineAgeMillis>Long.MAX_VALUE-millis?Long.MAX_VALUE:onlineAgeMillis+millis;
        long activeStep=cleared()?0:activeBetween(onlineAgeMillis,age);
        long symptomAge=symptomAgeMillis+activeStep;
        double immuneMillis=millis*immuneActivityRatio(millis);
        double load=burden,work=clearance;
        long recovery=recoveryMillis;
        if(recovery>=0)recovery=Math.max(0,recovery-millis);
        else if(age>=incubationMillis) {
            double resistance=effectiveResistance(suppressed);
            double response=CbcGcProgressionRules.clamp(protection*blueprint.hostResponse().immuneResponse());
            work=CbcGcProgressionRules.clearanceStep(work,immuneMillis,response,resistance);
            load=Math.max(.001,CbcGcProgressionRules.clamp(load+(resistance-response)
                    *(response>resistance?immuneMillis:millis)/(40.0*CbcGcProgressionRules.MINUTE)));
            if(work>=1){recovery=CbcGcProgressionRules.RECOVERY_MILLIS;load=0;}
        }
        var provisional=new CbcGcInfection(strainId,blueprint,firstInfectedAt,phaseStartedAt,Math.max(lastObservedAt,now),
                incubationMillis,latencyMillis,activeMillis,onlineTicksUntilCheck,deathsWhileInfected,
                age,symptomSeed,load,work,recovery,List.of(),scheduleStartedAtAge,symptomAge);
        var levels=new ArrayList<Integer>();
        for(int i=0;i<CbcGcSymptomModules.ALL.size();i++) {
            int previous=symptomLevels.isEmpty()?0:symptomLevels.get(i);
            if(recovery>=0) {
                // Recovery is monotonic and does not create symptoms that never manifested.
                // Retain a continuous fade by evaluating the frozen terminal expression.
                double terminal=rawLevel(i,protection);
                double raw=Math.min(previous,terminal*recovery/(double)CbcGcProgressionRules.RECOVERY_MILLIS);
                levels.add(recovery==0?0:CbcGcProgressionRules.level(raw,previous,previous));
            } else levels.add(CbcGcProgressionRules.level(provisional.rawLevel(i,protection),previous,
                    blueprint.level(CbcGcSymptomModules.ALL.get(i).id())));
        }
        var phase=provisional.snapshot(now);
        int remaining=onlineTicksUntilCheck;boolean due=false;
        if(onlineTicks>0) {
            int symptomTicks=cleared()?onlineTicks:(int)(symptomAge/50-symptomAgeMillis/50);
            remaining-=symptomTicks;
            if(remaining<=0) {
                if(phase.phase()==CbcGcDiseaseCourse.Phase.ACTIVE){remaining=CHECK_INTERVAL_TICKS;due=true;}
                else remaining=1; // boundary check remains pending, never starts a new attack in rest
            }
        }
        var state=new CbcGcInfection(strainId,blueprint,firstInfectedAt,phaseStartedAt,Math.max(lastObservedAt,now),
                incubationMillis,latencyMillis,activeMillis,remaining,deathsWhileInfected,age,symptomSeed,load,work,recovery,levels,
                scheduleStartedAtAge,symptomAge);
        return new Advance(state,state.snapshot(now),due);
    }
    public CbcGcInfection recurAfterDeath(long now) {
        return new CbcGcInfection(strainId,blueprint,firstInfectedAt,phaseStartedAt,Math.max(lastObservedAt,now),
                incubationMillis,latencyMillis,activeMillis,onlineTicksUntilCheck,
                deathsWhileInfected==Integer.MAX_VALUE?Integer.MAX_VALUE:deathsWhileInfected+1,
                onlineAgeMillis,symptomSeed,burden,clearance,recoveryMillis,symptomLevels,scheduleStartedAtAge,symptomAgeMillis);
    }
    /** Operator-only online age simulation; never consumes/rewinds real timestamps. */
    public CbcGcInfection debugElapse(long millis) {
        if(millis<0 || millis>CbcGcDiseaseCourse.MAX_MILLIS)throw new IllegalArgumentException("Invalid debug age");
        long age=onlineAgeMillis>Long.MAX_VALUE-millis?Long.MAX_VALUE:onlineAgeMillis+millis;
        return new CbcGcInfection(strainId,blueprint,firstInfectedAt,phaseStartedAt,lastObservedAt,
                incubationMillis,latencyMillis,activeMillis,onlineTicksUntilCheck,deathsWhileInfected,
                age,symptomSeed,burden,clearance,recoveryMillis,cleared()?symptomLevels:List.of(),
                scheduleStartedAtAge,symptomAgeMillis+(cleared()?0:activeBetween(onlineAgeMillis,age)));
    }
    public CompoundTag save() {
        var tag=new CompoundTag();tag.putInt("Version",VERSION);tag.putUUID("Strain",strainId);tag.putString("Config",blueprint.config());
        tag.putLong("FirstInfectedAt",firstInfectedAt);tag.putLong("PhaseStartedAt",phaseStartedAt);tag.putLong("LastObservedAt",lastObservedAt);
        tag.putLong("IncubationMillis",incubationMillis);tag.putLong("LatencyMillis",latencyMillis);tag.putLong("ActiveMillis",activeMillis);
        tag.putInt("OnlineTicksUntilCheck",onlineTicksUntilCheck);tag.putInt("DeathsWhileInfected",deathsWhileInfected);
        tag.putLong("OnlineAgeMillis",onlineAgeMillis);tag.putLong("SymptomSeed",symptomSeed);
        tag.putDouble("Burden",burden);tag.putDouble("Clearance",clearance);tag.putLong("RecoveryMillis",recoveryMillis);
        tag.putIntArray("SymptomLevels",symptomLevels);
        tag.putLong("ScheduleStartedAtAge",scheduleStartedAtAge);tag.putLong("SymptomAgeMillis",symptomAgeMillis);
        return tag;
    }
    public static Optional<CbcGcInfection> load(CompoundTag tag) {
        try {
            int version=tag.getInt("Version");
            if(version<1 || version>VERSION || !tag.hasUUID("Strain"))return Optional.empty();
            if(version>=5 && (!tag.contains("ScheduleStartedAtAge",net.minecraft.nbt.Tag.TAG_LONG)
                    || !tag.contains("SymptomAgeMillis",net.minecraft.nbt.Tag.TAG_LONG)))return Optional.empty();
            if(version>=4 && (!tag.contains("OnlineAgeMillis",net.minecraft.nbt.Tag.TAG_LONG)
                    || !tag.contains("SymptomSeed",net.minecraft.nbt.Tag.TAG_LONG)
                    || !tag.contains("Burden",net.minecraft.nbt.Tag.TAG_DOUBLE)
                    || !tag.contains("Clearance",net.minecraft.nbt.Tag.TAG_DOUBLE)
                    || !tag.contains("RecoveryMillis",net.minecraft.nbt.Tag.TAG_LONG)
                    || !tag.contains("SymptomLevels",net.minecraft.nbt.Tag.TAG_INT_ARRAY)))return Optional.empty();
            var blueprint=CbcGcPathogenBlueprint.parse(tag.getString("Config"));
            if(blueprint.isEmpty())return Optional.empty();
            int remaining=tag.getInt("OnlineTicksUntilCheck");
            if(version<6) {
                int oldInterval=(version<=2?10:5)*60*20;
                if(remaining<1 || remaining>oldInterval)return Optional.empty();
                remaining=Math.max(1,CHECK_INTERVAL_TICKS-(oldInterval-remaining));
            }
            long first=tag.getLong("FirstInfectedAt"),start=tag.getLong("PhaseStartedAt"),observed=tag.getLong("LastObservedAt");
            long age=version>=4?tag.getLong("OnlineAgeMillis"):Math.max(0,observed-start);
            // Legacy saves contain only last observed age: never add time elapsed since logout.
            return Optional.of(new CbcGcInfection(tag.getUUID("Strain"),blueprint.get(),first,start,observed,
                    tag.getLong("IncubationMillis"),tag.getLong("LatencyMillis"),tag.getLong("ActiveMillis"),remaining,
                    version>=2?tag.getInt("DeathsWhileInfected"):0,age,
                    version>=4?tag.getLong("SymptomSeed"):tag.getUUID("Strain").getMostSignificantBits()^first,
                    version>=4?tag.getDouble("Burden"):.25,version>=4?tag.getDouble("Clearance"):0,
                    version>=4?tag.getLong("RecoveryMillis"):-1,
                    version>=4?Arrays.stream(tag.getIntArray("SymptomLevels")).boxed().toList():List.of(),
                    version>=5?tag.getLong("ScheduleStartedAtAge"):Math.max(age,tag.getLong("IncubationMillis")+tag.getLong("LatencyMillis")),
                    version>=5?tag.getLong("SymptomAgeMillis"):Math.max(0,age-tag.getLong("IncubationMillis")-tag.getLong("LatencyMillis"))));
        } catch(IllegalArgumentException ignored){return Optional.empty();}
    }
}
