package net.mcreator.cbcgc.gametest;

import java.util.UUID;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.bio.CbcGcTreatment.Aid;
import net.mcreator.cbcgc.diagnostic.CbcGcExaminations;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.item.CbcGcTreatmentItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcTreatmentGameTests {
    private static final class Patient extends FakePlayer {
        final java.util.List<Component> messages=new java.util.ArrayList<>();
        Patient(GameTestHelper h) { super(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"pharmacy")); }
        // NeoForge FakePlayer is always invulnerable; model a survival patient for the syringe protection check.
        @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return isCreative(); }
        @Override public void sendSystemMessage(Component text) { messages.add(text); }
        @Override public void displayClientMessage(Component text,boolean overlay) { messages.add(text); }
    }
    private static Patient patient(GameTestHelper h) {
        var p=new Patient(h);
        p.setGameMode(GameType.SURVIVAL);
        p.messages.clear();
        return p;
    }
    private static int use(ServerPlayer p,Aid aid) {
        var item=aid==Aid.DRESSING?CbcGcModItems.EMERGENCY_STABILIZER.get():CbcGcModItems.PHARMACY.get(aid.id+"_tablet").get();
        var stack=new ItemStack(item);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        item.use(p.level(),p,InteractionHand.MAIN_HAND);
        return stack.getCount();
    }
    private static void advance(ServerPlayer p,int seconds) {
        for(int i=0;i<seconds;i++)CbcGcTreatment.second(p);
    }
    private static ItemStack load(GameTestHelper h,ServerPlayer p,CbcGcInjection dose) {
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());
        var ampoules=new ItemStack(CbcGcModItems.PHARMACY.get(dose.id+"_ampoule").get(),2);
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe);
        p.setItemInHand(InteractionHand.OFF_HAND,ampoules);
        p.getCooldowns().removeCooldown(syringe.getItem());
        p.setShiftKeyDown(false);
        syringe.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
        h.assertTrue(ampoules.getCount()==1 && CbcGcInjection.get(syringe)==dose,"one ampoule loaded");
        syringe.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
        h.assertValueEqual(ampoules.getCount(),1,"no second dose in a full syringe");
        return syringe;
    }
    private static void inject(GameTestHelper h,ServerPlayer p) {
        var syringe=p.getMainHandItem();
        p.setShiftKeyDown(true);
        var result=syringe.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        h.assertTrue(result.getResult().consumesAction() && p.getMainHandItem()==syringe
                && !CbcGcSyringePathogens.filled(syringe),"dose spent, same empty syringe remains");
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void takingMedicineIsNotADiagnosticTest(GameTestHelper h) {
        var healthy=patient(h);
        var infected=patient(h);
        long now=System.currentTimeMillis();
        var bp=CbcGcPathogenBlueprint.parse("chassis=genome:ssrna_rt,capsid:brick,envelope:naked,surface:classic;modules=blood_transmission:1").orElseThrow();
        var infection=CbcGcInfection.create(UUID.randomUUID(),bp,now);
        var rows=new net.minecraft.nbt.ListTag();
        rows.add(infection.debugElapse(infection.incubationMillis()).save());
        infected.getPersistentData().put(CbcGcInfections.KEY,rows);
        for(var p:java.util.List.of(healthy,infected)) {
            for(var aid:Aid.values())if(aid.tablet()) {
                h.assertValueEqual(use(p,aid),0,"always consumes "+aid);
                h.assertValueEqual(use(p,aid),0,"repeat consumes "+aid);
            }
            h.assertTrue(p.messages.isEmpty(),"no chat or HUD feedback");
        }
        var timers=CbcGcTreatment.cardTimers(healthy);
        h.assertTrue(timers.getInt(Aid.FAVIPIRAVIR.id)==600 && timers.equals(CbcGcTreatment.cardTimers(infected)),
                "card timers independent of diagnosis");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void blisterKeepsEightSeparateDosesAcrossSave(GameTestHelper h) {
        var p=patient(h);
        var lookup=h.getLevel().registryAccess();
        var pack=new ItemStack(CbcGcModItems.PHARMACY.get("ondansetron").get());
        h.assertValueEqual(pack.getMaxStackSize(),1,"one pack per slot");
        for(int i=8;i>0;i--) {
            h.assertValueEqual(CbcGcTreatmentItem.remaining(pack),i,"count before dose");
            p.setItemInHand(InteractionHand.OFF_HAND,pack);
            pack.getItem().use(p.level(),p,InteractionHand.OFF_HAND);
            h.assertTrue(CbcGcTreatment.active(p,Aid.ONDANSETRON),"medicine used");
            if(i==1)break;
            h.assertValueEqual(CbcGcTreatmentItem.remaining(pack),i-1,"one tablet spent");
            pack=ItemStack.parseOptional(lookup,(net.minecraft.nbt.CompoundTag)pack.save(lookup));
            advance(p,10);
        }
        h.assertTrue(pack.isEmpty(),"eighth dose consumes the pack");
        advance(p,179);
        h.assertTrue(CbcGcTreatment.active(p,Aid.ONDANSETRON),"timer refreshed");
        advance(p,1);
        h.assertFalse(CbcGcTreatment.active(p,Aid.ONDANSETRON),"durations do not stack");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void antibioticsWaitForBacteriaAndOldWoundIsRetired(GameTestHelper h) {
        var p=patient(h);
        var old=new net.minecraft.nbt.CompoundTag();
        old.putInt("infection",300);old.putInt("penicillin_v",80);
        p.getPersistentData().put("cbc_gc_treatment",old);
        advance(p,1);
        h.assertFalse(p.getPersistentData().contains("cbc_gc_treatment"),"removed legacy condition");
        h.assertValueEqual(use(p,Aid.PENICILLIN),0,"antibiotic consumed");
        h.assertFalse(CbcGcTreatment.active(p,Aid.PENICILLIN),"no invented antibiotic effect");
        h.assertValueEqual(use(p,Aid.DRESSING),1,"no bleed");
        h.assertValueEqual(use(p,Aid.FAVIPIRAVIR),0,"no infection required");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void antiviralsOnlySlowMatchingInfections(GameTestHelper h) {
        var p=patient(h);
        long now=System.currentTimeMillis();
        var rows=new net.minecraft.nbt.ListTag();
        for(String genome:java.util.List.of("dsdna","ssrna_plus","ssrna_minus","ssrna_rt")) {
            var bp=CbcGcPathogenBlueprint.parse("chassis=genome:"+genome+
                    ",capsid:brick,envelope:naked,surface:classic;modules=blood_transmission:1").orElseThrow();
            var infection=CbcGcInfection.create(UUID.randomUUID(),bp,now);
            rows.add(infection.debugElapse(infection.incubationMillis()).save());
        }
        p.getPersistentData().put(CbcGcInfections.KEY,rows);
        h.assertValueEqual(use(p,Aid.PENICILLIN),0,"antibiotic use independent of viral state");
        for(var aid:java.util.List.of(Aid.FAVIPIRAVIR,Aid.LAMIVUDINE)) {
            var before=CbcGcInfections.list(p,now);
            h.assertValueEqual(use(p,aid),0,"matching target");
            CbcGcInfections.tick(p,now,20);
            var after=CbcGcInfections.list(p,now);
            h.assertValueEqual(after.size(),4,"no instant deletion");
            var report=CbcGcProgressionDebug.capture(p,now).getList("Infections",net.minecraft.nbt.Tag.TAG_COMPOUND);
            for(int i=0;i<4;i++) {
                var baseline=before.get(i).advance(now,20).state();
                boolean expected=aid==Aid.FAVIPIRAVIR?i==1 || i==2:i==3;
                h.assertTrue(expected?after.get(i).burden()<baseline.burden():after.get(i).burden()==baseline.burden(),
                        "selective effect: "+aid+" / "+baseline.blueprint().genome());
                var row=report.getCompound(i);
                h.assertTrue(row.getUUID("Strain").equals(baseline.strainId())
                        && (row.getDouble("EffectiveResistance")<row.getDouble("Resistance"))==expected,
                        "debugger reflects the affected course only");
            }
            advance(p,600);
            h.assertFalse(CbcGcTreatment.active(p,aid),"effect ended");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void coughAndFeverMedicinesAreIndependent(GameTestHelper h) {
        var p=patient(h);
        CbcGcSimpleSymptoms.debugApply(p,"cough",4);
        h.assertValueEqual(use(p,Aid.DEXTROMETHORPHAN),0,"antitussive");
        h.assertFalse(p.getPersistentData().contains(CbcGcSensorySymptoms.COUGH_TICKS),"current cough ended");
        h.assertFalse(CbcGcSimpleSymptoms.debugApply(p,"cough",3),"moderate cough prevented");
        h.assertTrue(CbcGcSimpleSymptoms.debugApply(p,"cough",5),"residual severe cough");
        h.assertValueEqual(p.getPersistentData().getInt(CbcGcSensorySymptoms.COUGH_TICKS),60,"level two");
        h.assertValueEqual(use(p,Aid.PARACETAMOL),0,"fever medicine");
        h.assertValueEqual(use(p,Aid.ASPIRIN),0,"both medicines accepted");
        h.assertTrue(CbcGcExaminations.temperatureTarget(p,39)==37.5,"fever reduced");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void aspirinAndBleedingAreNotInterchangeableWithDressings(GameTestHelper h) {
        var p=patient(h);
        h.assertTrue(CbcGcThinSkin.debugStart(p,3),"bleeding");
        h.assertValueEqual(use(p,Aid.ASPIRIN),0,"aspirin allowed during bleeding");
        long start=p.level().getGameTime();
        h.assertValueEqual(use(p,Aid.TRANEXAMIC),0,"haemostatic");
        h.assertTrue(p.getPersistentData().getLong(CbcGcThinSkin.UNTIL)==start+100,"tablet leaves ongoing bleed intact");
        load(h,p,CbcGcInjection.TRANEXAMIC);
        inject(h,p);
        h.assertTrue(p.getPersistentData().getLong(CbcGcThinSkin.UNTIL)==start+50,"injection halves remaining time");
        load(h,p,CbcGcInjection.TRANEXAMIC);
        inject(h,p);
        h.assertTrue(p.getPersistentData().getLong(CbcGcThinSkin.UNTIL)==start+50,"no repeated halving");
        h.assertValueEqual(use(p,Aid.DRESSING),0,"dress wound");
        h.assertFalse(p.getPersistentData().contains(CbcGcThinSkin.UNTIL),"bleeding stopped");
        advance(p,121);
        h.assertValueEqual(use(p,Aid.ASPIRIN),0,"aspirin accepted");
        h.assertTrue(CbcGcExaminations.temperatureTarget(p,39)==38,"antipyretic target");
        h.assertFalse(CbcGcSimpleSymptoms.debugApply(p,"headache",2),"analgesic active");
        advance(p,120);
        h.assertTrue(CbcGcExaminations.temperatureTarget(p,39)==39,"fever can return");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void injectionAndTabletAffectDifferentBleedingEpisodes(GameTestHelper h) {
        var p=patient(h);
        load(h,p,CbcGcInjection.TRANEXAMIC);
        inject(h,p);
        h.assertTrue(p.messages.isEmpty(),"injection with no bleeding is silent");
        h.assertFalse(CbcGcTreatment.active(p,Aid.TRANEXAMIC),"injection has no preventive effect");
        h.assertValueEqual(use(p,Aid.TRANEXAMIC),0,"preventive tablet accepted");
        h.assertTrue(CbcGcThinSkin.debugStart(p,3),"new bleeding");
        h.assertTrue(p.getPersistentData().getLong(CbcGcThinSkin.UNTIL)==p.level().getGameTime()+50,"passive protection");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeDoseSurvivesSaveWithoutBecomingABloodSample(GameTestHelper h) {
        var p=patient(h);
        var syringe=load(h,p,CbcGcInjection.PARACETAMOL);
        var lookup=h.getLevel().registryAccess();
        var restored=ItemStack.parseOptional(lookup,(net.minecraft.nbt.CompoundTag)syringe.save(lookup));
        p.setItemInHand(InteractionHand.MAIN_HAND,restored);
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        h.assertTrue(CbcGcInjection.get(restored)==CbcGcInjection.PARACETAMOL,"serialized dose");
        h.assertFalse(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"no sample transfer");
        h.assertFalse(CbcGcEquipmentDisinfection.eligible(restored),"not empty");
        p.getPersistentData().putDouble("cbc_gc_temperature",39);
        inject(h,p);
        h.assertValueEqual(CbcGcExaminations.temperatureReading(p),375,"immediate fever relief");
        h.assertFalse(CbcGcTreatment.active(p,Aid.PARACETAMOL),"no tablet timer");
        h.assertTrue(CbcGcEquipmentDisinfection.eligible(restored),"empty after use");
        var blood=new CbcGcBloodSample(net.minecraft.resources.ResourceLocation.parse("minecraft:cow"),UUID.randomUUID(),"donor",0x990000,10);
        restored.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood);
        p.getCooldowns().removeCooldown(restored.getItem());
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.PHARMACY.get("ondansetron_ampoule").get()));
        restored.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
        h.assertTrue(restored.get(CbcGcModDataComponents.BLOOD_SAMPLE)==blood && CbcGcInjection.get(restored)==null
                && !p.getOffhandItem().isEmpty(),"cannot overwrite blood");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void antiemeticOnlyAttenuatesMatchingAttacks(GameTestHelper h) {
        var p=patient(h);
        h.assertValueEqual(use(p,Aid.ONDANSETRON),0,"antiemetic accepted");
        h.assertFalse(CbcGcSimpleSymptoms.debugApply(p,"vomiting",3),"moderate attack prevented");
        h.assertFalse(CbcGcSimpleSymptoms.debugApply(p,"nausea",2),"nausea prevented");
        h.assertTrue(CbcGcSimpleSymptoms.debugApply(p,"headache",1),"unrelated attack unchanged");
        h.assertTrue(CbcGcSimpleSymptoms.debugApply(p,"vomiting",5),"severe attack remains");
        h.assertValueEqual(CbcGcAnimatedSymptoms.attack(p,"vomiting").level,2,"attenuated");
        CbcGcSimpleSymptoms.debugApply(p,"nausea",5);
        h.assertTrue(p.hasEffect(MobEffects.CONFUSION),"residual nausea");
        CbcGcAnimatedSymptoms.start(p,"unconsciousness",1);
        var helper=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(3,2,3));
        helper.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        p.setPos(pos.getX()+1.5,pos.getY(),pos.getZ()+.5);
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());
        syringe.set(CbcGcModDataComponents.INJECTION,CbcGcInjection.ONDANSETRON);
        helper.setItemInHand(InteractionHand.MAIN_HAND,syringe);
        var server=h.getLevel().getServer();
        boolean pvp=server.isPvpAllowed();
        try {
            server.setPvpAllowed(false);
            syringe.getItem().interactLivingEntity(syringe,helper,p,InteractionHand.MAIN_HAND);
            h.assertTrue(CbcGcInjection.get(syringe)!=null && CbcGcAnimatedSymptoms.active(p,"vomiting"),"protected player");
            server.setPvpAllowed(true);
            h.assertTrue(syringe.getItem().interactLivingEntity(syringe,helper,p,InteractionHand.MAIN_HAND)
                    .consumesAction() && CbcGcInjection.get(syringe)==null,"another player can interrupt vomiting");
        } finally { server.setPvpAllowed(pvp); }
        h.assertFalse(CbcGcAnimatedSymptoms.active(p,"vomiting") || p.hasEffect(MobEffects.CONFUSION),"injection stops current attack");
        h.assertTrue(CbcGcAnimatedSymptoms.active(p,"unconsciousness"),"unrelated animation preserved");
        CbcGcAnimatedSymptoms.clear(p);
        h.succeed();
    }
}
