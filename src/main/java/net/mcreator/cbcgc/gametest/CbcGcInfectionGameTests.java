package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcInfectionGameTests {
    private static final long MINUTE=60_000L, HOUR=60*MINUTE;
    private static final String BODY="chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=";
    private static final String BASIC=BODY+"nausea:1";

    private static LivingEntity host(GameTestHelper h) { return h.spawn(EntityType.COW,2,2,2); }
    private static ServerPlayer player(GameTestHelper h) {
        return net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"infection-debug"));
    }
    private static ItemStack sample(String config,UUID id) {
        var stack=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        stack.set(CbcGcModDataComponents.PATHOGEN_CONFIG.get(),config);
        stack.set(CbcGcModDataComponents.STRAIN_ID.get(),id.toString());
        return stack;
    }
    private static CbcGcInfection assigned(GameTestHelper h,LivingEntity host,String config,long now) {
        h.assertTrue(CbcGcInfections.assign(host,sample(config,UUID.randomUUID()),now)==CbcGcInfections.Assignment.ADDED,"real sample assigned");
        return CbcGcInfections.list(host,now).getFirst();
    }
    private static void store(LivingEntity host,CbcGcInfection infection) {
        var list=new ListTag(); list.add(infection.save()); host.getPersistentData().put(CbcGcInfections.KEY,list);
    }
    private static void near(GameTestHelper h,double actual,double expected,String message) {
        h.assertTrue(Math.abs(actual-expected)<.000001,message);
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void blueprintsRejectMalformedDuplicateUnknownAndImpossibleConfigurations(GameTestHelper h) {
        h.assertTrue(CbcGcPathogenBlueprint.parse(BASIC).isPresent(),"physical workbench format accepted");
        for(String bad:List.of("",BODY,BODY+"nausea:6",BODY+"invented:1",BODY+"nausea:1,nausea:2",
                BASIC+";extra=1",BASIC.replace("genome:dsdna","genome:invented"),
                BODY+"latency:1,rapid_onset:1",BODY+"instability:1,genome_stability:1",
                BASIC.replace("genome:dsdna","genome:ssrna_rt"),"x".repeat(8193)))
            h.assertTrue(CbcGcPathogenBlueprint.parse(bad).isEmpty(),"unsafe configuration rejected before assignment");
        var blueprint=CbcGcPathogenBlueprint.parse(BASIC).orElseThrow();
        int[] leaked=blueprint.levels(); leaked[CbcGcPathogenModules.indexOf("nausea")]=5;
        h.assertValueEqual(blueprint.level("nausea"),1,"definition does not leak mutable module levels");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void assignmentDoesNotConsumeSampleOrRefreshAnExistingStrain(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis(); var id=UUID.randomUUID(); var stack=sample(BASIC,id);
        h.assertTrue(CbcGcInfections.assign(host,stack,now)==CbcGcInfections.Assignment.ADDED,"first assignment succeeds");
        var first=CbcGcInfections.list(host,now).getFirst();
        h.assertTrue(CbcGcInfections.assign(host,stack,now+MINUTE)==CbcGcInfections.Assignment.ALREADY_PRESENT,"replay is idempotent");
        h.assertTrue(CbcGcInfections.list(host,now+MINUTE).getFirst().save().equals(first.save()),"replay does not reset phase, timer or deadline");
        h.assertValueEqual(stack.getCount(),1,"admin test assignment does not consume the physical sample");
        h.assertTrue(CbcGcInfections.assign(host,sample(BODY+"cough:1",id),now)==CbcGcInfections.Assignment.STRAIN_MISMATCH,"same UUID cannot replace configuration");
        h.assertTrue(CbcGcInfections.assign(host,new ItemStack(Items.STONE),now)==CbcGcInfections.Assignment.INVALID_SAMPLE,"unrelated item rejected");
        var invalid=sample(BASIC,UUID.randomUUID()); invalid.set(CbcGcModDataComponents.STRAIN_ID.get(),"not-a-uuid");
        h.assertTrue(CbcGcInfections.assign(host,invalid,now)==CbcGcInfections.Assignment.INVALID_SAMPLE,"malformed UUID rejected");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void onlineCoursePreservesSeparateIncubationAndLatencyWithoutAutomaticExpiry(GameTestHelper h) {
        long now=System.currentTimeMillis(); var host=host(h);
        var infection=assigned(h,host,BODY+"nausea:1,latency:1",now);
        h.assertTrue(infection.activeMillis()==4*HOUR,"legacy duration retained as metadata, not an expiry");
        h.assertTrue(infection.latencyMillis()==5*MINUTE,"latency is a fixed post-incubation phase");
        h.assertTrue(infection.debugElapse(infection.incubationMillis()-1).snapshot(now).phase()==CbcGcDiseaseCourse.Phase.INCUBATION,"incubation before exact online boundary");
        h.assertTrue(infection.debugElapse(infection.incubationMillis()).snapshot(now).phase()==CbcGcDiseaseCourse.Phase.LATENT,"latency after online incubation");
        long activeAt=now+infection.incubationMillis()+infection.latencyMillis();
        var active=infection.debugElapse(infection.incubationMillis()+infection.latencyMillis());
        h.assertTrue(active.snapshot(now).phase()==CbcGcDiseaseCourse.Phase.ACTIVE,"active stage begins after both phases");
        near(h,active.snapshot(now).activeProgress(),0,"active progress not consumed by incubation or latency");
        h.assertValueEqual(active.symptomLevel("nausea",0),0,"individual symptom delay follows global phases");
        h.assertValueEqual(active.debugElapse(2*HOUR).symptomLevel("nausea",0),1,"installed symptom reaches its existing level");
        CbcGcInfections.tick(host,activeAt+4*HOUR,0);
        h.assertValueEqual(CbcGcInfections.list(host,activeAt+4*HOUR).size(),1,"wall time and old duration no longer remove infection");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void moduleDurationsAreFrozenOnceAndApprovedInitialRestPrecedesCycles(GameTestHelper h) {
        long now=System.currentTimeMillis(); var host=host(h);
        var infection=assigned(h,host,BODY+"nausea:1,persistence:5,slow_progression:5,dormancy:5,cyclic_activity:5",now);
        h.assertTrue(infection.activeMillis()==Math.round(4*HOUR*1.75*1.75),"both duration modules yield12.25active hours");
        var loaded=CbcGcInfection.load(infection.save()).orElseThrow();
        h.assertTrue(loaded.activeMillis()==infection.activeMillis(),"reload does not multiply durations again");
        var resting=loaded.debugElapse(loaded.incubationMillis());
        h.assertTrue(resting.snapshot(now).phase()==CbcGcDiseaseCourse.Phase.DORMANT,"approved initial rest starts after incubation");
        h.assertTrue(resting.debugElapse(10*HOUR).snapshot(now).phase()==CbcGcDiseaseCourse.Phase.ACTIVE,"cycle starts active after ten online hours of initial rest");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void offlineTimeAdvancesNeitherPhasesNorOnlineCheckCounter(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis(); var infection=assigned(h,host,BASIC,now);
        long activeAt=now+infection.incubationMillis();
        store(host,infection.debugElapse(infection.incubationMillis()));
        CbcGcInfections.tick(host,activeAt,20);
        int before=CbcGcInfections.list(host,activeAt).getFirst().onlineTicksUntilCheck();
        CbcGcInfections.tick(host,activeAt+2*HOUR,0);
        var resumed=CbcGcInfections.list(host,activeAt+2*HOUR).getFirst();
        h.assertValueEqual(resumed.onlineTicksUntilCheck(),before,"offline hours do not create due checks");
        near(h,resumed.snapshot(activeAt+2*HOUR).activeProgress(),1000.0/infection.activeMillis(),"only actual online second was accumulated");
        CbcGcInfections.tick(host,activeAt+2*HOUR,20);
        h.assertValueEqual(CbcGcInfections.list(host,activeAt+2*HOUR).getFirst().onlineTicksUntilCheck(),before-20,"only actual online steps count");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void checksFireOncePerThreeOnlineMinutesAndCommitBeforeHandlers(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis(); var infection=assigned(h,host,BASIC,now);
        long activeAt=now+infection.incubationMillis(); var count=new AtomicInteger();
        store(host,infection.debugElapse(infection.incubationMillis()));
        Consumer<CbcGcSymptomCheckEvent> listener=event->{
            if(event.entity()!=host) return;
            count.incrementAndGet();
            h.assertValueEqual(event.infection().onlineTicksUntilCheck(),CbcGcInfection.CHECK_INTERVAL_TICKS,"next deadline already committed");
            CbcGcInfections.tick(host,activeAt+3*MINUTE,0);
            CbcGcInfections.clear(host,null,activeAt+3*MINUTE);
        };
        NeoForge.EVENT_BUS.addListener(listener);
        try {
            h.assertValueEqual(CbcGcInfection.CHECK_INTERVAL_TICKS,3600,"three-minute interval at 20 TPS");
            for(int i=0;i<179;i++) CbcGcInfections.tick(host,activeAt+i*1000,20);
            h.assertValueEqual(count.get(),0,"no early check");
            CbcGcInfections.tick(host,activeAt+179000,20);
            h.assertValueEqual(count.get(),1,"one check at 3600 active online ticks");
            CbcGcInfections.tick(host,activeAt+3*MINUTE,20);
            h.assertValueEqual(count.get(),1,"handler clearing state cannot be overwritten or replayed");
        } finally { NeoForge.EVENT_BUS.unregister(listener); }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyCountersMigrateWithoutLosingInfectionsOrOfflineCatchUp(GameTestHelper h) {
        long now=System.currentTimeMillis();
        var blueprint=CbcGcPathogenBlueprint.parse(BASIC).orElseThrow();
        var original=CbcGcInfection.create(UUID.randomUUID(),blueprint,now);
        for(int version=1;version<=5;version++) for(int remaining:new int[]{12000,9000,6000,5000,3000,2400,1}) {
            int interval=version<=2?12000:6000;
            if(remaining>interval)continue;
            var saved=original.save(); saved.putInt("Version",version);
            saved.putInt("OnlineTicksUntilCheck",remaining); saved.putInt("DeathsWhileInfected",3);
            var migrated=CbcGcInfection.load(saved).orElseThrow();
            h.assertValueEqual(migrated.onlineTicksUntilCheck(),Math.max(1,remaining-interval+3600),"legacy migration preserves elapsed online time");
            h.assertTrue(migrated.strainId().equals(original.strainId()) && migrated.firstInfectedAt()==now
                    && migrated.activeMillis()==original.activeMillis(),"infection identity, age and frozen course survive migration");
            h.assertValueEqual(migrated.deathsWhileInfected(),version==1?0:3,"death history remains version-aware");
            h.assertTrue(CbcGcInfection.load(migrated.save()).orElseThrow().save().equals(migrated.save()),"current save is not migrated twice");
            var activeAt=now+migrated.incubationMillis();
            migrated=migrated.debugElapse(migrated.incubationMillis());
            h.assertFalse(migrated.advance(activeAt,0).checkDue(),"loading/offline phase advancement never fires a symptom check");
            if(remaining<=interval-3600) h.assertTrue(migrated.advance(activeAt,20).checkDue(),"overdue check occurs once on next real online step");
        }
        for(int invalid:new int[]{0,12001}) {
            var bad=original.save(); bad.putInt("Version",2); bad.putInt("OnlineTicksUntilCheck",invalid);
            h.assertTrue(CbcGcInfection.load(bad).isEmpty(),"malformed legacy timer is still rejected");
        }
        var invalidCurrent=original.save(); invalidCurrent.putInt("OnlineTicksUntilCheck",3601);
        h.assertTrue(CbcGcInfection.load(invalidCurrent).isEmpty(),"new saves retain strict three-minute timer validation");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void entitySaveLoadPreservesDiseaseAndClockRollbackCannotRegressIt(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis(); var infection=assigned(h,host,BASIC,now);
        long later=now+infection.incubationMillis()+HOUR;
        CbcGcInfections.tick(host,later,20);
        var before=CbcGcInfections.list(host,later).getFirst();
        var nbt=host.saveWithoutId(new CompoundTag());
        var loaded=EntityType.COW.create(h.getLevel()); loaded.load(nbt);
        var after=CbcGcInfections.list(loaded,later).getFirst();
        h.assertTrue(before.save().equals(after.save()),"actual entity serialization includes complete infection state");
        CbcGcInfections.tick(loaded,now,0);
        var rollback=CbcGcInfections.list(loaded,now).getFirst();
        near(h,rollback.snapshot(now).activeProgress(),before.snapshot(later).activeProgress(),"backward wall clock cannot rewind observed progress");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void boundedStorageRejectsOverflowAndCleansMalformedAndExpiredRecords(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis();
        for(int i=0;i<8;i++) assigned(h,host,BASIC,now);
        h.assertTrue(CbcGcInfections.assign(host,sample(BASIC,UUID.randomUUID()),now)==CbcGcInfections.Assignment.FULL,"ninth active strain rejected without replacing old records");
        h.assertValueEqual(CbcGcInfections.list(host,now).size(),8,"bounded infection map");
        var list=host.getPersistentData().getList(CbcGcInfections.KEY,Tag.TAG_COMPOUND);
        var malformed=new CompoundTag(); malformed.putInt("Version",999); list.add(malformed);
        CbcGcInfections.tick(host,now,0);
        h.assertValueEqual(host.getPersistentData().getList(CbcGcInfections.KEY,Tag.TAG_COMPOUND).size(),8,"malformed records pruned, valid ones preserved");
        CbcGcInfections.tick(host,now+CbcGcDiseaseCourse.MAX_MILLIS,0);
        h.assertValueEqual(CbcGcInfections.list(host,now+CbcGcDiseaseCourse.MAX_MILLIS).size(),8,"long absence never expires valid infections");
        h.assertTrue(CbcGcInfections.assign(host,sample(BASIC,UUID.randomUUID()),now+CbcGcDiseaseCourse.MAX_MILLIS)==CbcGcInfections.Assignment.FULL,"persistent carriers still occupy bounded slots");
        CbcGcInfections.clear(host,null,now);
        h.assertTrue(CbcGcInfections.assign(host,sample(BASIC,UUID.randomUUID()),now)==CbcGcInfections.Assignment.ADDED,"explicitly cleared slots can be reused");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void clonePreservesOnlineProgressAndGrantsGraceWithoutDeathRollback(GameTestHelper h) {
        long now=System.currentTimeMillis(); var old=host(h); var replacement=host(h);
        var infection=assigned(h,old,BASIC,now).debugElapse(3*HOUR);
        long activeStart=now+infection.incubationMillis()+infection.latencyMillis();
        long firstDeath=activeStart+Math.round(.9*infection.activeMillis());
        var first=infection.recurAfterDeath(firstDeath);
        near(h,first.snapshot(firstDeath).activeProgress(),infection.snapshot(now).activeProgress(),"death does not rewind online progress");
        h.assertTrue(first.firstInfectedAt()==now && first.deathsWhileInfected()==1,"infection and first-death fact persist");
        h.assertValueEqual(CbcGcInfection.load(first.save()).orElseThrow().deathsWhileInfected(),1,"death count survives NBT save/load");
        store(old,infection);
        CbcGcInfections.transferOnClone(old,replacement,true,firstDeath);
        var survivor=CbcGcInfections.list(replacement,firstDeath).getFirst();
        h.assertTrue(survivor.save().equals(first.save()),"death clone preserves infection exactly except death metadata");
        h.assertValueEqual(replacement.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE),18000,"fifteen online minutes grace");
        CbcGcInfections.transferOnClone(old,replacement,true,firstDeath+MINUTE);
        h.assertTrue(CbcGcInfections.list(replacement,firstDeath).getFirst().save().equals(survivor.save()),"replayed clone cannot count an extra death");
        long secondDeath=firstDeath+Math.round((.95-1.0/3.0)*infection.activeMillis());
        var second=survivor.recurAfterDeath(secondDeath);
        near(h,second.snapshot(secondDeath).activeProgress(),infection.snapshot(now).activeProgress(),"second death does not rewind disease");
        long thirdDeath=secondDeath+Math.round((.95-2.0/3.0)*infection.activeMillis());
        var third=second.recurAfterDeath(thirdDeath);
        near(h,third.snapshot(thirdDeath).activeProgress(),infection.snapshot(now).activeProgress(),"third death does not rewind disease");
        long preActive=now+infection.incubationMillis()+infection.latencyMillis()-1;
        var early=infection.recurAfterDeath(preActive);
        h.assertTrue(early.deathsWhileInfected()==1 && early.snapshot(preActive).phase()==infection.snapshot(preActive).phase(),
                "death before active phase keeps the current clinical stage and counts the death");
        var repeat=new CbcGcInfection(infection.strainId(),infection.blueprint(),now,now+167*HOUR,now+167*HOUR,
                infection.incubationMillis(),0,4*HOUR,CbcGcInfection.CHECK_INTERVAL_TICKS,0);
        store(replacement,repeat); CbcGcInfections.tick(replacement,now+168*HOUR,0);
        h.assertValueEqual(CbcGcInfections.list(replacement,now+168*HOUR).size(),1,"absolute168h deadline no longer expires carriers");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void suppressionOnlyReducesInstalledLightSymptomsAndNeverHeavyGate(GameTestHelper h) {
        long now=System.currentTimeMillis(); var host=host(h);
        var infection=assigned(h,host,BODY+"nausea:1,vomiting:1,blindness:1,bleeding:1,symptom_masking:5",now).debugElapse(3*HOUR);
        var event=new CbcGcSymptomCheckEvent(host,infection,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,.5));
        near(h,event.probabilityMultiplier("nausea"),.25,"suppression V reduces light chance by75percent");
        near(h,event.probabilityMultiplier("vomiting"),1,"medium symptoms not suppressed");
        near(h,event.probabilityMultiplier("blindness"),1,"heavy symptoms not suppressed");
        near(h,event.probabilityMultiplier("cough"),0,"uninstalled symptoms never run");
        var earlyInfection=assigned(h,host(h),BODY+"blindness:1",now);
        var early=new CbcGcSymptomCheckEvent(host,earlyInfection,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,.2));
        near(h,early.probabilityMultiplier("blindness"),0,"individual symptom delay cannot be bypassed by legacy phase snapshot");
        near(h,event.baseChance("nausea"),.15,"light I default chance matches documented standard");
        near(h,event.baseChance("vomiting"),.10,"medium I default chance matches documented standard");
        near(h,event.baseChance("blindness"),.05,"heavy I default chance uses stepped severity baseline");
        near(h,event.baseChance("bleeding"),.10,"thin skin retains its explicitly specified event chance");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void approvedSimpleSymptomsAreActuallyAppliedByServerCheckHandler(GameTestHelper h) {
        long now=System.currentTimeMillis(); var host=host(h);
        var infection=assigned(h,host,BODY+"nausea:5,appetite_loss:5,headache:3",now).debugElapse(3*HOUR);
        var check=new CbcGcSymptomCheckEvent(host,infection,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,0));
        // Deterministic seed retries make every positive-probability symptom observable without altering the production roll.
        for(int i=0;i<200 && !host.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION);i++)
            CbcGcSimpleSymptoms.onCheck(check);
        h.assertTrue(host.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION),"approved nausea effect is applied on a server check");
        for(int i=0;i<200 && (!host.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                || !host.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS));i++)
            CbcGcSimpleSymptoms.onCheck(check);
        h.assertTrue(host.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER),"approved appetite loss is Hunger III at V");
        h.assertTrue(host.getEffect(net.minecraft.world.effect.MobEffects.HUNGER).getAmplifier()==2,"appetite loss V has Hunger III");
        h.assertTrue(host.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                && host.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS).getAmplifier()==0,"headache III applies its complete Weakness I effect");
        var otherHost=host(h);
        var other=assigned(h,otherHost,BODY+"cough:5,fever:5,vomiting:5",now).debugElapse(3*HOUR);
        var otherCheck=new CbcGcSymptomCheckEvent(otherHost,other,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,0));
        for(int i=0;i<250 && (otherHost.getPersistentData().getInt(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.COUGH_TICKS)<=0
                || !otherHost.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                || !otherHost.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                || otherHost.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS).getDuration()<49*20);i++)
            CbcGcSimpleSymptoms.onCheck(otherCheck);
        h.assertTrue(otherHost.getPersistentData().getInt(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.COUGH_TICKS)>0,
                "live check starts the complete cough attack with sound and sprint restriction");
        h.assertTrue(otherHost.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS).getDuration()>=49*20,
                "fever V keeps its confirmed Weakness duration");
        h.assertTrue(otherHost.getEffect(net.minecraft.world.effect.MobEffects.HUNGER).getAmplifier()<=1,
                "fever Hunger I can coexist with newly complete vomiting Hunger II without exceeding the approved scale");
        var lockedPlayer=player(h);
        CbcGcVomitingLock.start(lockedPlayer,100);
        var attack=new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(lockedPlayer,otherHost);
        CbcGcVomitingLock.attack(attack);
        h.assertTrue(attack.isCanceled(),"vomiting lock cancels server-side attacks");
        h.assertTrue(CbcGcVomitingLock.active(lockedPlayer),"vomiting lock is server-owned and timed");
        var blindHost=h.spawn(EntityType.ZOMBIE,2,2,2);
        var blind=assigned(h,blindHost,BODY+"blindness:5",now).debugElapse(3*HOUR);
        var blindEvent=new CbcGcSymptomCheckEvent(blindHost,blind,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,0));
        near(h,blindEvent.baseChance("blindness"),.25,"blindness V uses heavy-symptom default chance; actual="+blindEvent.baseChance("blindness")+" level="+blind.blueprint().level("blindness"));
        CbcGcSimpleSymptoms.applyBlindness(blindHost,5);
        h.assertTrue(blindHost.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                && blindHost.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS).getDuration()>0
                && blindHost.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS).getDuration()<=30*20,
                "blindness V applies the specified 30-second effect");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void thinSkinStartsOnlyFromDamageAndHasThirtySecondRecovery(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis();
        var blueprint=CbcGcPathogenBlueprint.parse(BODY+"bleeding:5").orElseThrow();
        long infectedAt=now-blueprint.stats().incubationMinutes()*MINUTE
                -Math.round(CbcGcDiseaseCourse.BASE_ACTIVE_MILLIS*blueprint.stats().diseaseDurationMultiplier()*.9);
        h.assertTrue(CbcGcInfections.assign(host,sample(blueprint.config(),UUID.randomUUID()),infectedAt)==CbcGcInfections.Assignment.ADDED,
                "thin-skin strain assigned before its active check");
        CbcGcInfections.debugElapse(host,3*HOUR,now);
        CbcGcThinSkin.processAppliedDamage(host,1,0,0);
        h.assertTrue(host.getPersistentData().contains(CbcGcThinSkin.UNTIL),"thin skin is now a complete event-driven attack");
        h.assertValueEqual(host.getPersistentData().getLong(CbcGcThinSkin.COOLDOWN)
                -host.getPersistentData().getLong(CbcGcThinSkin.UNTIL),600L,"thirty seconds between end and next attack");
        long deadline=host.getPersistentData().getLong(CbcGcThinSkin.UNTIL);
        CbcGcThinSkin.processAppliedDamage(host,1,0,0);
        h.assertValueEqual(host.getPersistentData().getLong(CbcGcThinSkin.UNTIL),deadline,"damage cannot stack or refresh attack");
        h.assertFalse(CbcGcThinSkin.debugStart(host,5),"debug also respects the real attack cooldown");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void livestockAirAndContactRoutesUseStandardChancesAndCooldowns(GameTestHelper h) {
        long now=System.currentTimeMillis();
        var source=h.spawn(EntityType.COW,2,2,2);
        var blueprint=CbcGcPathogenBlueprint.parse(BODY+"livestock_transmission:5").orElseThrow();
        long infectedAt=now-blueprint.stats().incubationMinutes()*MINUTE-60_000;
        var strain=UUID.randomUUID();
        h.assertTrue(CbcGcInfections.assign(source,sample(blueprint.config(),strain),infectedAt)==CbcGcInfections.Assignment.ADDED,
                "infected animal with livestock route");
        CbcGcInfections.debugElapse(source,blueprint.stats().incubationMinutes()*MINUTE+MINUTE,now);
        var infection=CbcGcInfections.list(source,now).getFirst();
        var airTarget=h.spawn(EntityType.CHICKEN,2,2,2);
        airTarget.setPos(source.getX()+2.9,source.getY(),source.getZ());
        long gameTime=source.level().getGameTime()+1000;
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,airTarget,infection,CbcGcLivestockTransmission.Route.AIR,
                gameTime,now,.249)==CbcGcLivestockTransmission.Result.ADDED,"air route succeeds at level V below25percent");
        h.assertTrue(CbcGcInfections.list(airTarget,now).stream().anyMatch(i->i.strainId().equals(strain)),"air route copies the same real strain");
        var contactTarget=h.spawn(EntityType.SHEEP,2,2,2);
        contactTarget.setPos(source.getX()+.2,source.getY(),source.getZ());
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,contactTarget,infection,CbcGcLivestockTransmission.Route.CONTACT,
                gameTime,now,.249)==CbcGcLivestockTransmission.Result.ADDED,"contact route succeeds at level V below25percent");
        var playerTarget=player(h); playerTarget.setPos(source.getX()+2,source.getY(),source.getZ());
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,playerTarget,infection,CbcGcLivestockTransmission.Route.AIR,
                gameTime,now,.249)==CbcGcLivestockTransmission.Result.ADDED,"infected livestock can transmit to a player in radius");
        var outside=h.spawn(EntityType.COW,2,2,2); outside.setPos(source.getX()+3.01,source.getY(),source.getZ());
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,outside,infection,CbcGcLivestockTransmission.Route.AIR,
                gameTime,now,.0)==CbcGcLivestockTransmission.Result.INELIGIBLE,"air range is capped at three blocks");
        var failed=h.spawn(EntityType.COW,2,2,2); failed.setPos(source.getX()+1,source.getY(),source.getZ());
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,failed,infection,CbcGcLivestockTransmission.Route.AIR,
                gameTime,now,.25)==CbcGcLivestockTransmission.Result.FAILED_CHANCE,"level V chance is capped at25percent");
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,failed,infection,CbcGcLivestockTransmission.Route.AIR,
                gameTime+1,now,.0)==CbcGcLivestockTransmission.Result.COOLDOWN,"route cooldown prevents tick-by-tick rerolls");
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,failed,infection,CbcGcLivestockTransmission.Route.AIR,
                gameTime+CbcGcLivestockTransmission.ROUTE_COOLDOWN,now,.0)==CbcGcLivestockTransmission.Result.ADDED,
                "after standard cooldown next successful route attempt transfers infection");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void symptomDebuggerExposesCatalogAndOnlyTriggersImplementedEffects(GameTestHelper h) {
        h.assertTrue(CbcGcSymptomModules.ALL.size()==23,"debug UI source includes every physical symptom module");
        h.assertTrue(CbcGcSymptomDebug.supports("nausea",1),"nausea is available at selected level");
        h.assertTrue(CbcGcSymptomDebug.supports("headache",1),"headache I now has its supplied sound");
        h.assertTrue(CbcGcSymptomDebug.supports("headache",2),"headache II has its specified weakness effect");
        h.assertTrue(CbcGcSymptomDebug.supports("dizziness",5),"dizziness now has the requested camera-only sway");
        h.assertTrue(CbcGcSymptomDebug.supports("fatigue",5),"fatigue V now has its specified food loss");
        h.assertTrue(CbcGcSymptomDebug.supports("cough",5),"cough includes its supplied sound");
        h.assertTrue(CbcGcSymptomDebug.supports("vomiting",5),"vomiting now includes animation, particles, sound and full server lock");
        h.assertTrue(CbcGcSymptomDebug.supports("bleeding",5),"bleeding now includes ground blood");
        var target=h.spawn(EntityType.ZOMBIE,2,2,2);
        h.assertTrue(CbcGcSymptomDebug.apply(target,"nausea",5),"debug request applies supported symptom directly");
        for(int level=1;level<=5;level++) {
            target.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"nausea",level),"debug nausea I-V applies");
            h.assertTrue(target.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration()==(level+1)*80,
                    "nausea duration level "+level);
            target.removeEffect(net.minecraft.world.effect.MobEffects.HUNGER);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"appetite_loss",level),"debug appetite loss I-V applies");
            var hunger=target.getEffect(net.minecraft.world.effect.MobEffects.HUNGER);
            h.assertTrue(hunger.getDuration()==(level+1)*80
                    && hunger.getAmplifier()==(level==5?2:1),"appetite-loss doubles again without changing Hunger level "+level);
            target.removeEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"blindness",level),"debug blindness I-V applies");
            h.assertTrue(target.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS).getDuration()==(level+1)*5*20,
                    "blindness duration level "+level);
            target.removeEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            target.removeEffect(net.minecraft.world.effect.MobEffects.HUNGER);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"fever",level),"debug fever I-V applies");
            var weakness=target.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            h.assertTrue(weakness.getDuration()==(10+10*(level-1))*20 && weakness.getAmplifier()==0,
                    "fever Weakness level "+level);
            if(level>=4) {
                var feverHunger=target.getEffect(net.minecraft.world.effect.MobEffects.HUNGER);
                h.assertTrue(feverHunger.getDuration()==(level==4?4:5)*20 && feverHunger.getAmplifier()==0,
                        "fever Hunger level "+level);
            }
        }
        for(int level=1;level<=5;level++) {
            target.removeEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"fatigue",level),"debug fatigue applies complete Weakness effect at level "+level);
            var weakness=target.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            int expectedSeconds=20+10*(level-1);
            h.assertTrue(weakness!=null && weakness.getAmplifier()==(level==5?1:0)
                    && weakness.getDuration()==expectedSeconds*20,
                    "fatigue level "+level+" follows specified Weakness duration/amplifier");
        }
        h.assertTrue(CbcGcSymptomDebug.apply(target,"dizziness",5),"dizziness is available");
        h.assertTrue(CbcGcSymptomDebug.apply(target,"cough",5),"cough is available");
        h.assertTrue(CbcGcSymptomDebug.apply(target,"vomiting",5),"complete vomiting applies the whole attack");
        h.assertTrue(CbcGcSymptomDebug.apply(target,"bleeding",5),"complete bleeding is available");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void everySymptomLevelIsEitherCompleteOrHasNoPartialEffect(GameTestHelper h) {
        int complete=0;
        for(var symptom:CbcGcSymptomModules.ALL) for(int level=1;level<=5;level++) {
            var target=player(h);
            target.removeAllEffects();
            CbcGcThinSkin.clear(target);
            target.getPersistentData().remove(CbcGcThinSkin.COOLDOWN);
            target.getPersistentData().remove(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.COUGH_TICKS);
            boolean expected=switch(symptom.id()) {
                case "nausea","appetite_loss","fever","blindness","fatigue","headache","cough","dizziness","chills",
                        "tinnitus","coordination_loss","photophobia","confusion","bleeding","paralysis",
                        "muscle_weakness","critical_exhaustion","neurological_syndrome","respiratory_distress","organ_failure",
                        "vomiting","convulsions","unconsciousness" -> true;
                default -> false;
            };
            h.assertTrue(CbcGcSymptomDebug.supports(symptom.id(),level)==expected,
                    "catalog support matches complete specification: "+symptom.id()+" "+level);
            h.assertTrue(CbcGcSymptomDebug.apply(target,symptom.id(),level)==expected,
                    "debug accepts only complete level: "+symptom.id()+" "+level);
            if(expected) {
                complete++;
                if(!java.util.Set.of("cough","dizziness","chills","tinnitus","coordination_loss","confusion","bleeding","respiratory_distress","convulsions").contains(symptom.id())
                        && !(symptom.id().equals("headache") && level==1))
                    h.assertFalse(target.getActiveEffects().isEmpty(),"complete debuff symptom applies its effect");
                if(symptom.id().equals("headache") && level>=2) {
                    var weakness=target.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
                    h.assertTrue(weakness!=null && weakness.getAmplifier()==(level==5?1:0)
                             && weakness.getDuration()==(level+1)*40,"headache II-V doubled duration and amplifier");
                }
            } else {
                h.assertTrue(target.getActiveEffects().isEmpty(),"pending level leaves no partial debuff");
                h.assertFalse(target.getPersistentData().contains(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.COUGH_TICKS)
                        || target.getPersistentData().contains(CbcGcThinSkin.UNTIL),
                        "pending level leaves no partial attack timer");
            }
        }
        h.assertValueEqual(complete,115,"all 115 catalog levels are complete");
        var target=player(h);
        for(int level:new int[]{0,6}) for(var symptom:CbcGcSymptomModules.ALL)
            h.assertFalse(CbcGcSymptomDebug.apply(target,symptom.id(),level),"out-of-range level rejected");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void coughAndSensoryAttacksCoverEveryLevelAndExpirePrecisely(GameTestHelper h) {
        var target=host(h);
        for(int level=1;level<=5;level++) {
            h.assertTrue(CbcGcSymptomDebug.apply(target,"cough",level),"complete cough level "+level);
            h.assertValueEqual(target.getPersistentData().getInt(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.COUGH_TICKS),
                    (level+1)*20,"cough uses 2/3/4/5/6 seconds");
            int audioEnd=10; // opening clip: 0.48 seconds
            var previous=CbcGcSensorySymptoms.CoughCue.FIRST.sound.get();
            for(int tick=0;tick<(level+1)*20;tick++) {
                target.setSprinting(true);
                net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.tick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(target));
                h.assertFalse(target.isSprinting(),"sprint blocked throughout cough");
                var cue=CbcGcSensorySymptoms.coughFollowUp(target.getPersistentData().getInt(CbcGcSensorySymptoms.COUGH_TICKS));
                if(cue!=null) {
                    h.assertTrue(tick+1>audioEnd && cue.sound.get()!=previous,"cough clips alternate with breathing room");
                    previous=cue.sound.get();
                    int length=previous==CbcGcModSounds.SYMPTOM_COUGH.get()?20:10;
                    audioEnd=tick+1+(int)Math.ceil(length/cue.pitch);
                }
            }
            h.assertTrue(audioEnd<=(level+1)*20 && audioEnd>=level*20,"last cough finishes in the final second");
            h.assertFalse(target.getPersistentData().contains(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.COUGH_TICKS),
                    "cough timer expires exactly");
            target.setSprinting(true);
            net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.tick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(target));
            h.assertTrue(target.isSprinting(),"sprint allowed again after cough");
            h.assertFalse(target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),"walking is not slowed by cough");
            h.assertValueEqual(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.durationTicks("dizziness",level),
                    (2+2*level)*20,"dizziness duration stays unchanged");
            h.assertValueEqual(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.durationTicks("coordination_loss",level),
                    (2+2*level)*30,"coordination duration increases by fifty percent");
            h.assertValueEqual(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.durationTicks("headache",level),
                    (level+1)*40,"headache sound/input duration doubles at every level");
            target.removeAllEffects();
            h.assertTrue(CbcGcSymptomDebug.apply(target,"chills",level),"complete chills applies slowdown and audiovisual attack together");
            var slow=target.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            h.assertTrue(slow!=null && slow.getDuration()==(2+2*level)*40 && slow.getAmplifier()==(level>=4?1:0),
                    "chills Slowness I/II lasts exactly as long as sound and border");
            h.assertValueEqual(slow.getDuration(),net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.durationTicks("chills",level),
                    "server slowdown and client attack share one duration");
            target.removeAllEffects();
        }
        near(h,net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.DIZZINESS_STRENGTH/1.5,4,"all camera axes gain four times their previous amplitude");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void fatigueFiveRemovesTenFoodWithoutNegativeFoodOrInvalidSaturation(GameTestHelper h) {
        var target=player(h);
        for(int food:new int[]{20,14,5,0}) {
            target.removeAllEffects();
            target.getFoodData().setFoodLevel(food);
            target.getFoodData().setSaturation(food);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"fatigue",5),"fatigue V is complete");
            h.assertValueEqual(target.getFoodData().getFoodLevel(),Math.max(0,food-10),"subtract half the full bar, not half current food");
            h.assertTrue(target.getFoodData().getSaturationLevel()<=target.getFoodData().getFoodLevel(),"saturation cannot exceed remaining food");
            var weakness=target.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            h.assertTrue(weakness!=null && weakness.getAmplifier()==1 && weakness.getDuration()==1200,"fatigue V Weakness II lasts 60 seconds");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void headacheMouseScalingAccountsForVanillaCubicSensitivity(GameTestHelper h) {
        for(double original:new double[]{0,.1,.5,1}) for(int level=1;level<=5;level++) {
            double adjusted=net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.headacheSensitivity(original,level);
            double before=Math.pow(original*0.6F+0.2F,3);
            double after=Math.pow(adjusted*0.6F+0.2F,3);
            near(h,after/before,level==4?.3:level==5?.2:1,"actual camera turning is twice as slow: 30%/20%, even at minimum sensitivity");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void photophobiaOnlyTriggersForRapidDarkToBrightTransitions(GameTestHelper h) {
        var target=host(h);
        for(int level=1;level<=5;level++) {
            target.removeAllEffects();
            var fresh=host(h);
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,6,100,level);
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,14,120,level);
            var darkness=fresh.getEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
            var slow=fresh.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            h.assertTrue(darkness!=null && slow!=null && darkness.getAmplifier()==0 && slow.getAmplifier()==0
                    && darkness.getDuration()==(level+1)*20 && slow.getDuration()==(level+1)*20,"both effects use level duration");
            fresh.removeAllEffects();
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,14,121,level);
            h.assertTrue(fresh.getActiveEffects().isEmpty(),"standing in bright light does not retrigger");
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,6,200,level);
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,14,221,level);
            h.assertTrue(fresh.getActiveEffects().isEmpty(),"transition taking more than a second does not trigger");
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,6,300,level);
            net.mcreator.cbcgc.bio.CbcGcPhotophobia.sample(fresh,13,301,level);
            h.assertTrue(fresh.getActiveEffects().isEmpty(),"light below fourteen is insufficient");
        }
        long now=System.currentTimeMillis();
        var infection=assigned(h,target,BODY+"photophobia:5,bleeding:5",now);
        var check=new CbcGcSymptomCheckEvent(target,infection,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,0));
        for(int i=0;i<200;i++) CbcGcSimpleSymptoms.onCheck(check);
        h.assertTrue(target.getActiveEffects().isEmpty(),"photophobia never uses periodic checks");
        h.assertFalse(target.getPersistentData().contains(CbcGcThinSkin.UNTIL),"thin skin never uses periodic checks");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void completeThinSkinDamageScalePreservesAbsorption(GameTestHelper h) {
        double[] totals={2,2,5,5,9}; int[] seconds={4,4,5,5,6};
        for(int level=1;level<=5;level++) {
            var target=host(h);
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION,2000,19));
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,2000,4));
            target.setAbsorptionAmount(80);
            h.assertTrue(CbcGcThinSkin.debugStart(target,level),"starts complete attack level "+level);
            long base=target.level().getGameTime();
            CbcGcThinSkin.tick(target,base+9);
            near(h,target.getAbsorptionAmount(),80,"first hit waits half a second");
            for(int t=10;t<=seconds[level-1]*20;t+=10) CbcGcThinSkin.tick(target,base+t);
            near(h,target.getAbsorptionAmount(),80-totals[level-1]*2,"approved total bypasses Resistance but preserves gold hearts");
            near(h,target.getHealth(),target.getMaxHealth(),"absorption protects normal hearts");
            CbcGcThinSkin.tick(target,base+seconds[level-1]*20+1);
            h.assertFalse(target.getPersistentData().contains(CbcGcThinSkin.UNTIL),"bleed expires");
            h.assertFalse(CbcGcThinSkin.debugStart(target,level),"post-attack cooldown prevents restarting");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void controlSymptomsCoverAllLevelsAndRestoreAfterLastTick(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var target=host(h);
            net.mcreator.cbcgc.bio.CbcGcControlSymptoms.start(target,"confusion",level);
            h.assertTrue(net.mcreator.cbcgc.bio.CbcGcControlSymptoms.leftBlocked(target),"confusion blocks left actions");
            for(int t=0;t<(45+15*level)*20;t++) net.mcreator.cbcgc.bio.CbcGcControlSymptoms.tick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(target));
            h.assertFalse(net.mcreator.cbcgc.bio.CbcGcControlSymptoms.leftBlocked(target),"left input restored at end");
            double x=target.getX(); float yaw=target.getYRot();
            net.mcreator.cbcgc.bio.CbcGcControlSymptoms.start(target,"paralysis",level);
            int duration=(6+2*level)*20;
            for(int t=0;t<duration;t++) {
                target.setPos(x+1,target.getY(),target.getZ()); target.setYRot(yaw+20); target.setDeltaMovement(1,1,1);
                net.mcreator.cbcgc.bio.CbcGcControlSymptoms.tick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(target));
                near(h,target.getX(),x,"paralysis restores location"); near(h,target.getYRot(),yaw,"paralysis restores rotation");
                near(h,target.getDeltaMovement().lengthSqr(),0,"paralysis forbids movement and jumping");
            }
            h.assertFalse(net.mcreator.cbcgc.bio.CbcGcControlSymptoms.paralyzed(target),"paralysis restores control after its exact duration");
            near(h,net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.hearingGain(level),level<3?1:level==3?.55:level==4?.25:0,"hearing reduction gains fifteen percentage points, capped at silence");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void registeredServerTickUpdatesRealPersistentState(GameTestHelper h) {
        var host=host(h); long now=System.currentTimeMillis();
        var definition=CbcGcPathogenBlueprint.parse(BASIC).orElseThrow();
        var state=CbcGcInfection.create(UUID.randomUUID(),definition,now).debugElapse(definition.stats().incubationMinutes()*MINUTE+1000);
        store(host,state); host.tickCount=20;
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(host));
        h.assertValueEqual(CbcGcInfections.list(host,System.currentTimeMillis()).getFirst().onlineTicksUntilCheck(),
                CbcGcInfection.CHECK_INTERVAL_TICKS-20,"registered event handler advances online disease counter");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void debugCommandsRequireOperatorAndUseActualHeldSample(GameTestHelper h) {
        var player=player(h); player.getInventory().setItem(0,sample(BASIC,UUID.randomUUID()));
        var dispatcher=h.getLevel().getServer().getCommands().getDispatcher();
        var admin=player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        try {
            h.assertValueEqual(dispatcher.execute("cbc_gc bio infect @s",admin),1,"registered admin assignment command works");
            h.assertValueEqual(dispatcher.execute("cbc_gc bio infect @s",admin),0,"repeated admin command does not reset infection");
            h.assertValueEqual(dispatcher.execute("cbc_gc bio status @s",admin),1,"status reads real infection");
            int checkTicks=CbcGcInfections.list(player,System.currentTimeMillis()).getFirst().onlineTicksUntilCheck();
            h.assertValueEqual(dispatcher.execute("cbc_gc bio elapse @s 3600",admin),1,"operator can test phases without waiting an hour");
            var aged=CbcGcInfections.list(player,System.currentTimeMillis()).getFirst();
            h.assertTrue(aged.snapshot(System.currentTimeMillis()).phase()==CbcGcDiseaseCourse.Phase.ACTIVE,"debug elapsed time reaches actual active phase");
            h.assertValueEqual(aged.onlineTicksUntilCheck(),checkTicks,"debug time advancement does not schedule catch-up checks");
            boolean rejected=false;
            try { dispatcher.execute("cbc_gc bio clear @s",admin.withPermission(0)); }
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected) { rejected=true; }
            h.assertTrue(rejected,"non-operator cannot use clear/infect/status subtree");
            h.assertValueEqual(dispatcher.execute("cbc_gc bio clear @s",admin),1,"operator clear removes real state");
            h.assertTrue(CbcGcInfections.list(player,System.currentTimeMillis()).isEmpty(),"clear leaves no infection");
            h.assertValueEqual(player.getMainHandItem().getCount(),1,"debug commands do not consume sample");
        } catch(com.mojang.brigadier.exceptions.CommandSyntaxException exception) { throw new AssertionError(exception); }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void statusReportBuildsAndSerializesActualOutputForEveryStrain(GameTestHelper h) {
        var player=player(h); long now=System.currentTimeMillis();
        var first=assigned(h,player,BASIC,now);
        assigned(h,player,BODY+"fever:5",now);
        var second=CbcGcInfections.list(player,now).stream().filter(infection->!infection.strainId().equals(first.strainId())).findFirst().orElseThrow();
        var messages=new java.util.ArrayList<net.minecraft.network.chat.Component>();
        var source=player.createCommandSourceStack().withPermission(2).withSource(new net.minecraft.commands.CommandSource() {
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component component){messages.add(component);}
            @Override public boolean acceptsSuccess(){return true;}
            @Override public boolean acceptsFailure(){return true;}
            @Override public boolean shouldInformAdmins(){return false;}
        });
        var dispatcher=h.getLevel().getServer().getCommands().getDispatcher();
        try {
            h.assertValueEqual(dispatcher.execute("cbc_gc bio status @s",source),2,"real output enabled: report returns both strains");
            var strainIds=new java.util.HashSet<String>();
            int notes=0,modules=0;
            for(var message:messages) {
                var encoded=net.minecraft.network.chat.ComponentSerialization.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,message).getOrThrow();
                var restored=net.minecraft.network.chat.ComponentSerialization.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,encoded).getOrThrow();
                var reencoded=net.minecraft.network.chat.ComponentSerialization.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,restored).getOrThrow();
                h.assertTrue(reencoded.equals(encoded),"every output row survives component serialization without changing its wire representation");
                if(message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text) {
                    if(text.getKey().equals("command.cbc_gc.bio.report.strain")) {
                        h.assertTrue(text.getArgs().length==1 && text.getArgs()[0] instanceof String,"strain UUID is passed as a string, never a UUID object");
                        strainIds.add((String)text.getArgs()[0]);
                    }
                    if(text.getKey().equals("command.cbc_gc.bio.report.notes")) {
                        notes++;
                        h.assertTrue(java.util.Arrays.equals(text.getArgs(),new Object[]{3600,3}),
                                "report notes use the actual three-minute interval");
                    }
                    if(text.getKey().equals("command.cbc_gc.bio.report.module")) modules++;
                }
            }
            h.assertTrue(strainIds.equals(java.util.Set.of(first.strainId().toString(),second.strainId().toString())),"full UUID of each strain is retained");
            h.assertValueEqual(notes,2,"report reaches the end of both strain sections");
            h.assertTrue(modules>=2,"module rows are actually built, not skipped by silent output");
            messages.clear();
            h.assertValueEqual(dispatcher.execute("cbc_gc bio clear @s",source),2,"clear both strains after report test");
            messages.clear();
            h.assertValueEqual(dispatcher.execute("cbc_gc bio status @s",source),0,"empty report also builds successfully");
            h.assertTrue(messages.stream().anyMatch(message->message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                    && text.getKey().equals("command.cbc_gc.bio.report.empty")),"empty report sends its expected message");
        } catch(com.mojang.brigadier.exceptions.CommandSyntaxException exception) { throw new AssertionError(exception); }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void nonDeathPlayerClonePreservesStateWithoutNewRollOrDurationMultiplication(GameTestHelper h) {
        long now=System.currentTimeMillis(); var original=player(h); var copy=player(h);
        var infection=assigned(h,original,BODY+"nausea:1,slow_progression:5",now);
        CbcGcInfections.clone(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(copy,original,false));
        var restored=CbcGcInfections.list(copy,System.currentTimeMillis()).getFirst();
        h.assertTrue(restored.strainId().equals(infection.strainId()) && restored.firstInfectedAt()==infection.firstInfectedAt()
                && restored.phaseStartedAt()==infection.phaseStartedAt() && restored.activeMillis()==infection.activeMillis(),
                "non-death clone carries original phase, absolute origin and frozen duration");
        h.assertFalse(original.getPersistentData().contains(CbcGcInfections.KEY),"source consumed once");
        CbcGcInfections.clone(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(copy,original,false));
        h.assertValueEqual(CbcGcInfections.list(copy,System.currentTimeMillis()).size(),1,"clone replay cannot duplicate records");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void corruptedTimersAreRejectedAndDuplicateRecordsKeepEarlierDeadline(GameTestHelper h) {
        long now=System.currentTimeMillis(); var blueprint=CbcGcPathogenBlueprint.parse(BASIC).orElseThrow(); var id=UUID.randomUUID();
        var first=CbcGcInfection.create(id,blueprint,now);
        for(String key:List.of("FirstInfectedAt","PhaseStartedAt","LastObservedAt","IncubationMillis","LatencyMillis","ActiveMillis")) {
            var bad=first.save(); bad.putLong(key,Long.MAX_VALUE);
            h.assertTrue(CbcGcInfection.load(bad).isEmpty(),"unbounded or inconsistent persisted timer rejected: "+key);
        }
        var bad=first.save(); bad.putInt("OnlineTicksUntilCheck",0);
        h.assertTrue(CbcGcInfection.load(bad).isEmpty(),"zero interval cannot turn into per-tick attacks");
        var host=host(h); var records=new ListTag();
        records.add(CbcGcInfection.create(id,blueprint,now+MINUTE).save()); records.add(first.save());
        host.getPersistentData().put(CbcGcInfections.KEY,records);
        CbcGcInfections.tick(host,now+MINUTE,0);
        var normalized=CbcGcInfections.list(host,now+MINUTE);
        h.assertValueEqual(normalized.size(),1,"duplicate persistent entries do not create duplicate infections");
        h.assertTrue(normalized.getFirst().firstInfectedAt()==now,"later duplicate cannot extend absolute deadline");
        h.succeed();
    }
}
