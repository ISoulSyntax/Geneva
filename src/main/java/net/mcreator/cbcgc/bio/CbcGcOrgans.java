package net.mcreator.cbcgc.bio;

import java.util.*;
import net.mcreator.cbcgc.block.CbcGcCouchBlock;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Six host-local reversible systems; gameplay consequences live in CbcGcOrganEffects. */
public final class CbcGcOrgans {
    public static final String KEY="cbc_gc_organs";
    public static final int VERSION=1;
    public record Link(String symptom,CbcGcOrganRules.System system,double functional,double damaging) {}
    public static final List<Link> LINKS=List.of(
            link("cough","respiratory",.2,0),link("respiratory_distress","respiratory",1,.8),
            link("headache","nervous",.2,0),link("dizziness","nervous",.2,0),link("tinnitus","nervous",.15,0),
            link("coordination_loss","nervous",.4,0),link("photophobia","nervous",.2,0),
            link("confusion","nervous",.6,0),link("paralysis","nervous",.7,0),
            link("blindness","nervous",.3,0),link("unconsciousness","nervous",.7,0),
            link("convulsions","nervous",.6,.3),link("neurological_syndrome","nervous",1,1),
            link("bleeding","circulatory",.8,.6),link("fever","circulatory",.2,0),
            link("chills","circulatory",.15,0),link("fatigue","circulatory",.15,0),
            link("muscle_weakness","circulatory",.2,0),
            link("nausea","digestive",.25,0),link("appetite_loss","digestive",.3,0),
            link("vomiting","digestive",.7,0),link("critical_exhaustion","digestive",.4,0),
            link("critical_exhaustion","circulatory",.4,.2),
            link("fever","liver",.1,0),link("fever","kidneys",.1,0),
            link("organ_failure","respiratory",.8,.7),link("organ_failure","nervous",.8,.7),
            link("organ_failure","circulatory",.8,.7),link("organ_failure","digestive",.8,.7),
            link("organ_failure","liver",.8,.7),link("organ_failure","kidneys",.8,.7));
    private static Link link(String symptom,String system,double functional,double damaging) {
        return new Link(symptom,Objects.requireNonNull(CbcGcOrganRules.System.find(system)),functional,damaging);
    }
    public static Map<CbcGcOrganRules.System,CbcGcOrganRules.State> load(CompoundTag tag) {
        var result=new EnumMap<CbcGcOrganRules.System,CbcGcOrganRules.State>(CbcGcOrganRules.System.class);
        if(tag.getInt("Version")!=VERSION)return result;
        var rows=tag.getList("Systems",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(24,rows.size());i++) {
            var row=rows.getCompound(i);var system=CbcGcOrganRules.System.find(row.getString("Id"));
            if(system==null || !row.contains("Disruption",Tag.TAG_DOUBLE) || !row.contains("Damage",Tag.TAG_DOUBLE))continue;
            try {
                var state=new CbcGcOrganRules.State(row.getDouble("Disruption"),row.getDouble("Damage"));
                result.merge(system,state,(a,b)->new CbcGcOrganRules.State(Math.max(a.disruption(),b.disruption()),Math.max(a.damage(),b.damage())));
            }catch(IllegalArgumentException ignored){}
        }
        return result;
    }
    public static CompoundTag save(Map<CbcGcOrganRules.System,CbcGcOrganRules.State> states) {
        var tag=new CompoundTag();tag.putInt("Version",VERSION);var rows=new ListTag();
        for(var system:CbcGcOrganRules.System.values()) {
            var state=states.getOrDefault(system,CbcGcOrganRules.State.HEALTHY);
            if(state.healthy())continue;
            var row=new CompoundTag();row.putString("Id",system.id);
            row.putDouble("Disruption",state.disruption());row.putDouble("Damage",state.damage());rows.add(row);
        }
        tag.put("Systems",rows);return tag;
    }
    /** Max expression per symptom across infections; duplicate strains cannot multiply the same symptom. */
    public static Map<CbcGcOrganRules.System,CbcGcOrganRules.Pressure> pressure(LivingEntity host,List<CbcGcInfection> infections) {
        var functional=new HashMap<String,Double>();var damaging=new HashMap<String,Double>();
        for(var infection:infections) {
            if(infection.cleared() || infection.resting() || CbcGcImmuneData.symptomsSuppressed(host,infection.strainId())
                    || infection.snapshot(0).phase()!=CbcGcDiseaseCourse.Phase.ACTIVE)continue;
            double protection=CbcGcImmuneData.protection(host,infection.strainId());
            for(var symptom:CbcGcSymptomModules.ALL) {
                int level=infection.symptomLevel(symptom.id(),protection);
                double frequency=infection.symptomFrequency(symptom.id(),protection);
                functional.merge(symptom.id(),level/5.0*frequency,Math::max);
                damaging.merge(symptom.id(),Math.max(0,(level-2)/3.0)*frequency,Math::max);
            }
        }
        var result=new EnumMap<CbcGcOrganRules.System,CbcGcOrganRules.Pressure>(CbcGcOrganRules.System.class);
        for(var system:CbcGcOrganRules.System.values()) {
            double function=0,damage=0;
            for(var link:LINKS)if(link.system()==system) {
                function+=link.functional()*functional.getOrDefault(link.symptom(),0.0);
                damage+=link.damaging()*damaging.getOrDefault(link.symptom(),0.0);
            }
            result.put(system,new CbcGcOrganRules.Pressure(CbcGcOrganRules.clamp(function),CbcGcOrganRules.clamp(damage)));
        }
        return result;
    }
    public static void tick(LivingEntity host,List<CbcGcInfection> infections,int onlineTicks) {
        if(!(host.level() instanceof ServerLevel level) || !level.getServer().isSameThread() || !host.isAlive())return;
        if(onlineTicks<0 || onlineTicks>20)throw new IllegalArgumentException("Bounded organ tick required");
        if(onlineTicks==0)return;
        var root=host.getPersistentData();
        double recovery=1;
        var stress=CbcGcMedicationLoad.Stress.NONE;
        var care=CbcGcCouchBlock.Care.NORMAL;
        if(host instanceof net.minecraft.server.level.ServerPlayer player) {
            recovery=CbcGcMedicationLoad.recovery(player,onlineTicks);
            care=CbcGcCouchBlock.care(player,onlineTicks);
            recovery*=care.multiplier;
            if(root.contains(CbcGcMedicationLoad.KEY)) {
                stress=CbcGcMedicationLoad.stress(root.getCompound(CbcGcMedicationLoad.KEY));
                CbcGcMedicationLoad.advance(player,onlineTicks,stress,care==CbcGcCouchBlock.Care.INFUSION);
            }
        }
        if(infections.isEmpty() && !root.contains(KEY) && stress.excess()==0)return;
        CbcGcOrganCrises.tick(host,0); // Latch exact full injury before passive repair can lower it.
        var states=load(host.getPersistentData().getCompound(KEY));var pressures=pressure(host,infections);
        for(var system:CbcGcOrganRules.System.values()) {
            var state=states.getOrDefault(system,CbcGcOrganRules.State.HEALTHY);
            var next=CbcGcOrganRules.step(state,pressures.get(system),onlineTicks*50L,recovery,stress.forOrgan(system));
            if(CbcGcOrganCrises.active(host,system)) {
                boolean stabilized=CbcGcOrganCrises.support(host,system,onlineTicks,care);
                next=new CbcGcOrganRules.State(next.disruption(),stabilized?.95:1);
            }
            states.put(system,next);
        }
        if(states.values().stream().allMatch(CbcGcOrganRules.State::healthy))host.getPersistentData().remove(KEY);
        else host.getPersistentData().put(KEY,save(states));
    }
    /** Clone copies current values, including after death; no instant heal and no extra death penalty. */
    public static void transfer(LivingEntity original,LivingEntity replacement) {
        for(String key:List.of(CbcGcOrganEffects.KEY,CbcGcOrganEffects.FOOD_REMAINDER,
                CbcGcMedicationLoad.KEY,CbcGcMedicationLoad.STRAIN,CbcGcTreatment.KEY)) {
            if(original.getPersistentData().contains(key))replacement.getPersistentData().put(key,original.getPersistentData().get(key).copy());
            else replacement.getPersistentData().remove(key);
            original.getPersistentData().remove(key);
        }
        var state=load(original.getPersistentData().getCompound(KEY));
        original.getPersistentData().remove(KEY);
        if(state.isEmpty())replacement.getPersistentData().remove(KEY);
        else replacement.getPersistentData().put(KEY,save(state));
    }
    /** Detached read only. Pressure and state are global to the host, never to the selected strain. */
    public static CompoundTag snapshot(LivingEntity host,List<CbcGcInfection> infections) {
        var states=load(host.getPersistentData().getCompound(KEY));var pressures=pressure(host,infections);
        var root=new CompoundTag();root.putInt("Version",VERSION);root.put("Effects",CbcGcOrganEffects.snapshot(host));var rows=new ListTag();
        var stress=CbcGcMedicationLoad.stress(host.getPersistentData().getCompound(CbcGcMedicationLoad.KEY));
        for(var system:CbcGcOrganRules.System.values()) {
            var state=states.getOrDefault(system,CbcGcOrganRules.State.HEALTHY);var pressure=pressures.get(system);
            double overload=stress.forOrgan(system);
            pressure=new CbcGcOrganRules.Pressure(CbcGcOrganRules.clamp(pressure.functional()+overload),
                    CbcGcOrganRules.clamp(pressure.damaging()+overload));
            var row=new CompoundTag();row.putString("Id",system.id);row.putDouble("Function",state.function());
            row.putDouble("Disruption",state.disruption());row.putDouble("Damage",state.damage());
            row.putDouble("Pressure",pressure.functional());row.putDouble("DamagePressure",pressure.damaging());
            row.putInt("Tier",CbcGcOrganEffects.tier(host,system));
            row.putBoolean("CanCrisis",CbcGcOrganCrises.supported(system));
            row.putString("Trend",CbcGcOrganCrises.active(host,system)?"crisis":pressure.damaging()>0?"accumulating"
                    :pressure.functional()>state.disruption()?"strained"
                    :state.disruption()>pressure.functional() || state.damage()>0?"recovering"
                    :state.healthy()?"healthy":"stable");
            rows.add(row);
        }
        root.put("Systems",rows);return root;
    }
    private CbcGcOrgans() {}
}
