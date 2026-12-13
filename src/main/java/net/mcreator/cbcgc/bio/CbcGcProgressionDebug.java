package net.mcreator.cbcgc.bio;

import java.util.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned read-only snapshots. Display clocks are never used as gameplay clocks. */
public final class CbcGcProgressionDebug {
    private static final String WATCH="cbc_gc_progression_debug_watch",LAST="cbc_gc_progression_debug_refresh";
    public static boolean allowed(ServerPlayer player,LivingEntity target) {
        return (player.isCreative() || player.hasPermissions(2)) && player.isAlive() && !player.isSpectator()
                && (player.getMainHandItem().is(CbcGcModItems.PROGRESSION_DEBUG)
                    || player.getOffhandItem().is(CbcGcModItems.PROGRESSION_DEBUG))
                && target.isAlive() && player.level()==target.level()
                && (target==player || player.canInteractWithEntity(target,0));
    }
    public static void open(ServerPlayer player,LivingEntity target) {
        if(!allowed(player,target)) {
            player.displayClientMessage(Component.translatable("debug.cbc_gc.progression.denied"),true);return;
        }
        player.getPersistentData().putUUID(WATCH,target.getUUID());
        send(player,target,true);
    }
    public static void refresh(net.minecraft.world.entity.player.Player sender,CbcGcProgressionDebugRequest request) {
        if(!(sender instanceof ServerPlayer player)
                || !(player.serverLevel().getEntity(request.targetId()) instanceof LivingEntity target)
                || !allowed(player,target))return;
        var state=player.getPersistentData();
        if(!state.hasUUID(WATCH) || !state.getUUID(WATCH).equals(target.getUUID()))return;
        long tick=player.serverLevel().getGameTime();
        if(state.contains(LAST) && tick-state.getLong(LAST)<10)return;
        send(player,target,false);
    }
    public static boolean watching(ServerPlayer player,LivingEntity target) {
        var data=player.getPersistentData();return data.hasUUID(WATCH) && data.getUUID(WATCH).equals(target.getUUID());
    }
    public static void publish(ServerPlayer player,LivingEntity target) {
        if(allowed(player,target) && watching(player,target))send(player,target,false);
    }
    private static void send(ServerPlayer player,LivingEntity target,boolean open) {
        player.getPersistentData().putLong(LAST,player.serverLevel().getGameTime());
        var data=capture(target,System.currentTimeMillis());
        // The debug tool is available to creative players, but /seed may be operator-only.
        var seed=player.serverLevel().getServer().getCommands().getDispatcher().getRoot().getChild("seed");
        if(seed!=null && seed.canUse(player.createCommandSourceStack()))
            data.putLong("WorldSeed",player.serverLevel().getSeed());
        PacketDistributor.sendToPlayer(player,new CbcGcProgressionDebugSnapshot(open,data));
    }
    public static CompoundTag capture(LivingEntity target,long now) {
        var root=new CompoundTag();root.putInt("TargetId",target.getId());root.putUUID("Target",target.getUUID());
        root.putString("Name",target.getDisplayName().getString());root.putLong("CapturedAt",now);
        root.putFloat("Health",target.getHealth());root.putFloat("MaxHealth",target.getMaxHealth());
        root.putInt("GraceTicks",target.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE));
        var store=CbcGcImmuneData.get((net.minecraft.server.level.ServerLevel)target.level());
        List<Integer> innate=target instanceof ServerPlayer?store.playerCode(target.getUUID()):List.of();
        root.putIntArray("Innate",innate);root.putBoolean("PlayerImmunity",target instanceof ServerPlayer);
        if(target instanceof ServerPlayer player) {
            root.put("Memory",store.acquired(target.getUUID()).save());
            root.put("Treatment",CbcGcMedicationLoad.snapshot(player));
        }
        var infections=new ListTag();var current=CbcGcInfections.list(target,now);
        root.put("Organs",CbcGcOrgans.snapshot(target,current));
        for(var infection:current) {
            double protection=CbcGcImmuneData.protection(target,infection.strainId());
            infections.add(infectionSnapshot(target,infection,protection,store.strainCode(infection.strainId()).orElse(List.of()),innate));
        }
        root.put("Infections",infections);return root;
    }
    public static CompoundTag infectionSnapshot(CbcGcInfection infection,double protection,List<Integer> code,List<Integer> innate) {
        return infectionSnapshot(null,infection,protection,code,innate);
    }
    private static CompoundTag infectionSnapshot(LivingEntity target,CbcGcInfection infection,double protection,List<Integer> code,List<Integer> innate) {
        var row=infection.save();var profile=infection.blueprint().hostResponse();
        row.putString("Phase",infection.cleared()?(infection.recoveryMillis()>0?"recovery":"finished"):
                infection.snapshot(0).phase().name().toLowerCase(Locale.ROOT));
        row.putLong("PhaseRemaining",phaseRemaining(infection));
        row.putBoolean("Resting",infection.resting());row.putBoolean("Cleared",infection.cleared());
        row.putDouble("Protection",protection);row.putIntArray("Code",code);
        int innatePercent=code.isEmpty() || innate.isEmpty()?0:CbcGcImmuneCodes.protectionPercent(innate,code);
        row.putInt("InnatePercent",innatePercent);
        double activity=infection.cleared()?0:infection.immuneActivityRatio(0);
        double response=CbcGcProgressionRules.clamp(protection*profile.immuneResponse());
        double resistance=infection.effectiveResistance(target!=null && CbcGcTreatment.suppressed(target,infection));
        row.putDouble("ImmuneRate",activity);
        row.putDouble("Resistance",profile.resistance());
        row.putDouble("EffectiveResistance",resistance);
        row.putDouble("Response",response);
        row.putDouble("LearningRate",code.isEmpty() || innate.isEmpty()?0:
                profile.recognition()*profile.immuneResponse()*activity*(innatePercent<20?.25:1));
        // Same bounds as the online step. This is a direction, never a predicted cure time.
        double work=infection.clearance();
        double next=CbcGcProgressionRules.clearanceStep(work,1000*activity,response,resistance);
        row.putString("ClearanceTrend",infection.cleared()?"complete":infection.onlineAgeMillis()<infection.incubationMillis()?"pending":
                next>work?"rising":next<work?"falling":"idle");
        row.putLong("InitialRest",profile.initialRestMillis());row.putLong("CyclePhase",profile.cyclicPhaseMillis());
        row.putInt("MolecularUnits",infection.molecularUnits());row.putBoolean("Contagious",CbcGcTransmission.contagious(infection,0));
        var symptoms=new ListTag();
        for(int index=0;index<CbcGcSymptomModules.ALL.size();index++) {
            var symptom=CbcGcSymptomModules.ALL.get(index);int maximum=infection.blueprint().level(symptom.id());
            if(maximum==0)continue;
            var detail=new CompoundTag();detail.putString("Id",symptom.id());detail.putInt("Maximum",maximum);
            int level=infection.symptomLevel(symptom.id(),protection);
            detail.putInt("Level",level);
            detail.putInt("TreatedLevel",target==null?level:CbcGcTreatment.symptomLevel(target,symptom.id(),level));
            detail.putInt("StoredLevel",infection.symptomLevels().isEmpty()?level:infection.symptomLevels().get(index));
            long delay=CbcGcProgressionRules.delay(infection.symptomSeed(),index,symptom.severity().ordinal(),profile.rapidOnset());
            long rise=CbcGcProgressionRules.rise(infection.symptomSeed(),index,profile.slowProgression());
            long adjustedRise=Math.max(1,Math.round(rise*(1+.75*protection)));
            detail.putLong("Delay",delay);detail.putLong("DelayRemaining",Math.max(0,delay-infection.activeAge()));
            detail.putLong("Rise",adjustedRise);
            detail.putDouble("Growth",CbcGcProgressionRules.clamp((infection.activeAge()-delay)/(double)adjustedRise));
            detail.putDouble("Frequency",infection.symptomFrequency(symptom.id(),protection));symptoms.add(detail);
        }
        row.put("Symptoms",symptoms);return row;
    }
    /** -1 means no scheduled transition, not an estimated automatic cure. */
    public static long phaseRemaining(CbcGcInfection infection) {
        if(infection.cleared())return infection.recoveryMillis();
        long age=infection.onlineAgeMillis();
        if(age<infection.incubationMillis())return infection.incubationMillis()-age;
        long global=infection.incubationMillis()+infection.latencyMillis();
        if(age<global)return global-age;
        long elapsed=age-infection.scheduleStartedAtAge(),rest=infection.blueprint().hostResponse().initialRestMillis();
        if(elapsed<rest)return rest-elapsed;
        long cycle=infection.blueprint().hostResponse().cyclicPhaseMillis();
        return cycle>0?cycle-(elapsed-rest)%cycle:-1;
    }
    private CbcGcProgressionDebug() {}
}
