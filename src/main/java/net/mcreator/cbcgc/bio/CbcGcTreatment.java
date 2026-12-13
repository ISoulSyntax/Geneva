package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcSymptomActivePayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Online treatment timers belong to the patient, never to samples or immune memory. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcTreatment {
    public enum Aid {
        DRESSING("emergency_stabilizer"), RESPIRATORY("respiratory_kit"), CARDIAC("cardiac_kit"),
        ASPIRIN("aspirin",120), PENICILLIN("penicillin_v",0), ONDANSETRON("ondansetron",180), TRANEXAMIC("tranexamic_acid",120),
        PARACETAMOL("paracetamol",180), DEXTROMETHORPHAN("dextromethorphan",360),
        FAVIPIRAVIR("favipiravir",600), LAMIVUDINE("lamivudine",600);
        public final String id;
        final int seconds;
        Aid(String id) { this(id,-1); }
        Aid(String id,int seconds) { this.id=id;this.seconds=seconds; }
        public boolean tablet() { return seconds>=0; }
    }
    static final String KEY="cbc_gc_treatment";
    private static final Aid[] TIMED=java.util.Arrays.stream(Aid.values())
            .filter(a->a.seconds>0).toArray(Aid[]::new);

    public static boolean active(LivingEntity target,Aid aid) {
        return target.getPersistentData().contains(KEY) && target.getPersistentData().getCompound(KEY).getInt(aid.id)>0;
    }
    public static int symptomLevel(LivingEntity entity,String symptom,int level) {
        int reduction=switch(symptom) {
            case "headache" -> active(entity,Aid.ASPIRIN)?2:active(entity,Aid.PARACETAMOL)?1:0;
            case "cough" -> active(entity,Aid.DEXTROMETHORPHAN)?3:0;
            case "nausea","vomiting" -> active(entity,Aid.ONDANSETRON)?3:0;
            default -> 0;
        };
        return Math.max(0,level-reduction);
    }
    /** Game susceptibility groups, not a clinical classification. */
    private static Aid antiviral(CbcGcInfection infection) {
        if(infection.cleared() || infection.onlineAgeMillis()<infection.incubationMillis()
                || infection.blueprint().hostResponse().type()!=CbcGcPathogenType.VIRUS)return null;
        return switch(infection.blueprint().genome()) {
            case "ssrna_plus","ssrna_minus" -> Aid.FAVIPIRAVIR;
            case "ssrna_rt" -> Aid.LAMIVUDINE;
            default -> null;
        };
    }
    public static boolean suppressed(LivingEntity patient,CbcGcInfection infection) {
        var drug=antiviral(infection);
        return drug!=null && active(patient,drug);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer p && p.tickCount%20==0 && p.isAlive())second(p);
    }
    public static void second(ServerPlayer p) {
        var root=p.getPersistentData();
        if(!root.contains(KEY))return;
        var tag=root.getCompound(KEY);
        // Retire the prototype condition and its course from existing player data.
        tag.remove("wound");
        tag.remove("infection");
        tag.remove(Aid.PENICILLIN.id);
        for(var aid:TIMED) {
            int left=tag.getInt(aid.id);
            if(left>1)tag.putInt(aid.id,left-1);
            else if(left==1)tag.remove(aid.id);
        }
        if(tag.isEmpty())root.remove(KEY);
    }
    public static CompoundTag cardTimers(ServerPlayer p) {
        var tag=p.getPersistentData().getCompound(KEY);
        var result=new CompoundTag();
        for(var aid:TIMED)if(tag.getInt(aid.id)>0)result.putInt(aid.id,tag.getInt(aid.id));
        return result;
    }
    /** Taking a tablet must never act as a diagnostic test. Only effect resolution sees infections. */
    public static boolean use(ServerPlayer p,Aid aid) {
        if(!p.isAlive() || p.isSpectator())return false;
        if(aid==Aid.DRESSING) {
            if(p.getPersistentData().getLong(CbcGcThinSkin.UNTIL)<=p.level().getGameTime())return false;
            CbcGcThinSkin.clear(p);
            return true;
        }
        if(aid==Aid.RESPIRATORY || aid==Aid.CARDIAC) {
            var system=aid==Aid.RESPIRATORY?CbcGcOrganRules.System.RESPIRATORY:CbcGcOrganRules.System.CIRCULATORY;
            return CbcGcOrganCrises.stabilize(p,system);
        }
        CbcGcMedicationLoad.take(p,aid);
        if(aid.seconds>0) {
            var tag=p.getPersistentData().getCompound(KEY);
            tag.putInt(aid.id,aid.seconds);
            p.getPersistentData().put(KEY,tag);
        }
        if(aid==Aid.ASPIRIN)PacketDistributor.sendToPlayer(p,new CbcGcSymptomActivePayload("headache",0,0));
        if(aid==Aid.DEXTROMETHORPHAN) {
            p.getPersistentData().remove(CbcGcSensorySymptoms.COUGH_TICKS);
            PacketDistributor.sendToPlayer(p,new CbcGcSymptomActivePayload("cough",0,0));
        }
        return true;
    }
    private CbcGcTreatment() {}
}
