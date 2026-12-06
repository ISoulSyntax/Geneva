package net.mcreator.cbcgc.bio;

import java.util.*;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;

/** Persistent online-only fictional critical states. Debug/medicine can stop a crisis explicitly. */
public final class CbcGcOrganCrises {
    public static final String KEY="cbc_gc_organ_crises";
    public static final int RESCUE_COOLDOWN=10*60*20;
    private static final List<CbcGcOrganRules.System> SYSTEMS=List.of(CbcGcOrganRules.System.RESPIRATORY,
            CbcGcOrganRules.System.NERVOUS,CbcGcOrganRules.System.CIRCULATORY);
    public static boolean active(LivingEntity host,CbcGcOrganRules.System system) {
        return host.getPersistentData().getCompound(KEY).getCompound(system.id).getBoolean("Active");
    }
    public static CompoundTag snapshot(LivingEntity host){return host.getPersistentData().getCompound(KEY).copy();}
    public static void reset(LivingEntity host,CbcGcOrganRules.System system) {
        boolean was=active(host,system);var data=host.getPersistentData().getCompound(KEY);data.remove(system.id);
        if(data.isEmpty())host.getPersistentData().remove(KEY);else host.getPersistentData().put(KEY,data);
        if(was && system==CbcGcOrganRules.System.NERVOUS && host instanceof ServerPlayer player)CbcGcNeurologicalSymptoms.stopCritical(player);
    }
    public static void tick(LivingEntity host,int ticks) {
        if(!(host.level() instanceof ServerLevel) || !host.isAlive())return;
        if(ticks<0 || ticks>20)throw new IllegalArgumentException("Bounded crisis step required");
        var data=host.getPersistentData().getCompound(KEY);
        var organs=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY));
        boolean grace=host.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE)>0;
        for(var system:SYSTEMS) {
            var row=data.getCompound(system.id);
            int cooldown=Math.max(0,Math.min(RESCUE_COOLDOWN,row.getInt("Cooldown")));
            if(cooldown>0)row.putInt("Cooldown",Math.max(0,cooldown-ticks));
            boolean critical=organs.getOrDefault(system,CbcGcOrganRules.State.HEALTHY).damage()>=1;
            if(!row.getBoolean("Active") && critical && cooldown==0 && !grace) {
                row.putBoolean("Active",true);row.putInt("Elapsed",0);
                if(system==CbcGcOrganRules.System.NERVOUS && host instanceof ServerPlayer player) {
                    if(CbcGcNeurologicalSymptoms.active(player))CbcGcNeurologicalSymptoms.stopCritical(player);
                    CbcGcNeurologicalSymptoms.start(player,5);
                }
            }
            // Write onset before damage/events: no repeated starts if a handler re-enters.
            if(!row.isEmpty()){data.put(system.id,row);host.getPersistentData().put(KEY,data);}
            if(row.getBoolean("Active")) {
                int previous=Math.max(0,row.getInt("Elapsed")),elapsed=(int)Math.min(Integer.MAX_VALUE,(long)previous+ticks);
                row.putInt("Elapsed",elapsed);
                if(system==CbcGcOrganRules.System.NERVOUS) {
                    int duration=CbcGcNeurologicalSymptoms.shakeTicks(5);
                    if(host instanceof ServerPlayer player && !CbcGcNeurologicalSymptoms.active(player) && elapsed<duration)
                        CbcGcNeurologicalSymptoms.resumeCritical(player,duration-elapsed);
                    if(elapsed>=duration && !grace)host.hurt(CbcGcDamageTypes.symptom(host.level(),CbcGcDamageTypes.ORGAN_CRISIS),Float.MAX_VALUE);
                }else if(previous/20!=elapsed/20) {
                    if(system==CbcGcOrganRules.System.CIRCULATORY && host instanceof ServerPlayer player)
                        player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT,SoundSource.PLAYERS,.8F,1.15F);
                    host.hurt(CbcGcDamageTypes.symptom(host.level(),system==CbcGcOrganRules.System.RESPIRATORY
                            ?CbcGcDamageTypes.RESPIRATORY_DISTRESS:CbcGcDamageTypes.ORGAN_CRISIS),2);
                }
            }
            if(!row.getBoolean("Active") && row.getInt("Cooldown")==0)data.remove(system.id);else data.put(system.id,row);
            if(!host.isAlive())break;
        }
        if(data.isEmpty())host.getPersistentData().remove(KEY);else host.getPersistentData().put(KEY,data);
    }
    /** Temporary creative-test rescue. Treats active respiratory/circulatory crises only. */
    public static int stabilize(LivingEntity host) {
        if(!(host.level() instanceof ServerLevel) || !host.isAlive())return 0;
        var data=host.getPersistentData().getCompound(KEY);
        var organs=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY));int count=0;
        for(var system:List.of(CbcGcOrganRules.System.RESPIRATORY,CbcGcOrganRules.System.CIRCULATORY)) {
            if(!active(host,system))continue;
            var row=new CompoundTag();row.putInt("Cooldown",RESCUE_COOLDOWN);data.put(system.id,row);
            var previous=organs.getOrDefault(system,CbcGcOrganRules.State.HEALTHY);
            organs.put(system,new CbcGcOrganRules.State(previous.disruption(),Math.min(.875,previous.damage())));count++;
        }
        if(count>0) {
            host.getPersistentData().put(KEY,data);host.getPersistentData().put(CbcGcOrgans.KEY,CbcGcOrgans.save(organs));
            CbcGcOrganEffects.apply(host,0,true);
        }
        return count;
    }
    public static void transfer(LivingEntity original,LivingEntity replacement,boolean death) {
        var data=snapshot(original);original.getPersistentData().remove(KEY);
        if(death)for(var system:SYSTEMS) {
            var row=data.getCompound(system.id);row.remove("Active");row.remove("Elapsed");
            if(row.getInt("Cooldown")>0)data.put(system.id,row);else data.remove(system.id);
        }
        if(data.isEmpty())replacement.getPersistentData().remove(KEY);else replacement.getPersistentData().put(KEY,data);
    }
    private CbcGcOrganCrises() {}
}
