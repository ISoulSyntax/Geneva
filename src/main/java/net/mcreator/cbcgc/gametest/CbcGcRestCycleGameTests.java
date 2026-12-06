package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcRestCycleGameTests {
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private static CbcGcInfection infection(String modules) {
        return CbcGcInfection.create(UUID.randomUUID(),CbcGcPathogenBlueprint.parse(
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules="+modules).orElseThrow(),System.currentTimeMillis());
    }
    private static void near(GameTestHelper h,double a,double b,String message) {h.assertTrue(Math.abs(a-b)<1e-9,message+": "+a+" != "+b);}
    private static void store(net.minecraft.world.entity.LivingEntity entity,CbcGcInfection state) {
        var rows=new ListTag();rows.add(state.save());entity.getPersistentData().put(CbcGcInfections.KEY,rows);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void initialDormancyFollowsIncubationAndLatencyBeforeIndividualDelays(GameTestHelper h) {
        var state=infection("cough:5,dormancy:1,latency:1");
        long start=state.incubationMillis()+state.latencyMillis();
        h.assertTrue(state.debugElapse(start-1).snapshot(0).phase()==CbcGcDiseaseCourse.Phase.LATENT,"global latency comes before rest");
        var rest=state.debugElapse(start);
        h.assertTrue(rest.resting() && rest.activeAge()==0,"initial rest starts with no symptom-clock progress");
        h.assertTrue(rest.debugElapse(2*HOUR-1).resting(),"initial rest lasts exactly two online hours");
        var awake=rest.debugElapse(2*HOUR);
        h.assertFalse(awake.resting(),"initial rest finishes");
        h.assertValueEqual(awake.symptomLevel("cough",0),0,"own symptom delay has not been consumed in rest");
        long delay=CbcGcProgressionRules.delay(awake.symptomSeed(),0,0,0);
        h.assertValueEqual(awake.debugElapse(delay+1).symptomLevel("cough",0),1,"first existing level starts after own active-time delay");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void cyclicRestPausesSymptomAgeAndCheckCounterWithoutResettingOnWake(GameTestHelper h) {
        var state=infection("cough:5,cyclic_activity:1");
        state=state.debugElapse(state.incubationMillis()+30*MINUTE);
        var data=state.save();data.putInt("OnlineTicksUntilCheck",1234);state=CbcGcInfection.load(data).orElseThrow();
        h.assertTrue(state.resting(),"cycle starts its rest window after thirty active minutes");
        long age=state.activeAge();long seed=state.symptomSeed();
        var step=state.advance(System.currentTimeMillis(),20,0);
        h.assertFalse(step.checkDue(),"no periodic attack in rest");
        h.assertTrue(step.state().activeAge()==age && step.state().onlineTicksUntilCheck()==1234,"both symptom clocks paused");
        var awake=step.state().debugElapse(30*MINUTE-1000);
        h.assertFalse(awake.resting(),"next cycle resumes activity");
        h.assertTrue(awake.activeAge()==age && awake.symptomSeed()==seed,"growth and schedule continue, never restart");
        var next=awake.advance(System.currentTimeMillis(),20,0).state();
        h.assertTrue(next.activeAge()==age+1000,"new active second counts");
        h.assertValueEqual(next.onlineTicksUntilCheck(),1214,"remaining check time resumes without reset");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void restMasksDevelopedSymptomsButPreservesTheirProgress(GameTestHelper h) {
        var state=infection("cough:5,cyclic_activity:1");
        state=state.debugElapse(state.incubationMillis()+29*MINUTE).advance(System.currentTimeMillis(),20,0).state();
        int level=state.symptomLevel("cough",0);
        h.assertTrue(level>0,"symptom developed during active window");
        var rest=state.debugElapse(MINUTE);
        h.assertValueEqual(rest.symptomLevel("cough",0),0,"no new manifestation while dormant");
        near(h,rest.symptomFrequency("cough",0),0,"no new attack frequency in rest");
        var awake=rest.debugElapse(30*MINUTE);
        h.assertTrue(awake.symptomLevel("cough",0)>=level,"developed level not lost on wake");
        h.assertValueEqual(awake.blueprint().level("cough"),5,"pathogen modules never rewritten");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void restHalvesImmuneWorkWithoutWeakeningStoredProtection(GameTestHelper h) {
        var original=infection("cough:5,dormancy:1");
        var rest=original.debugElapse(original.incubationMillis());
        var awake=rest.debugElapse(2*HOUR);
        near(h,rest.immuneActivityRatio(1000),.5,"rest immune work ratio");
        near(h,awake.immuneActivityRatio(1000),1,"active immune work ratio");
        var sleepingStep=rest.advance(System.currentTimeMillis(),20,.9).state();
        var activeStep=awake.advance(System.currentTimeMillis(),20,.9).state();
        near(h,sleepingStep.clearance(),activeStep.clearance()*.5,"clearance progresses at half rate");
        near(h,rest.burden()-sleepingStep.burden(),(awake.burden()-activeStep.burden())*.5,"load suppression half effective");
        for(int i=0;i<60*60 && !rest.cleared();i++)rest=rest.advance(System.currentTimeMillis(),20,.9).state();
        h.assertTrue(rest.cleared(),"sufficient immunity can still clear an infection during initial rest");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void actualWorldLearningIsHalfSpeedDuringRestAndExistingPairsAreNotReduced(GameTestHelper h) {
        var original=infection("cough:5,dormancy:1");
        var rest=original.debugElapse(original.incubationMillis());var awake=rest.debugElapse(2*HOUR);
        UUID patient=UUID.randomUUID();var root=new CompoundTag();var people=new ListTag();var person=new CompoundTag();
        person.putUUID("Id",patient);person.putIntArray("Code",List.of(0,1,2,3,4));people.add(person);root.put("Players",people);
        var strains=new ListTag();var definition=new CompoundTag();definition.putUUID("Id",original.strainId());
        definition.putIntArray("Code",List.of(0,5,20,21,22));strains.add(definition);root.put("Strains",strains);
        var sleepingStore=CbcGcImmuneData.load(root,h.getLevel().registryAccess());
        var activeStore=CbcGcImmuneData.load(root,h.getLevel().registryAccess());
        sleepingStore.tickImmunity(patient,List.of(rest),MINUTE);activeStore.tickImmunity(patient,List.of(awake),MINUTE);
        near(h,sleepingStore.acquired(patient).strengths().get(5),activeStore.acquired(patient).strengths().get(5)*.5,"actual SavedData learning is half speed");
        near(h,sleepingStore.protection(patient,original.strainId())-.2,(activeStore.protection(patient,original.strainId())-.2)*.5,"weighted pair grows slowly, innate response unchanged");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void dormantInfectionRemainsContagiousAndBothAssaysStillDetectIt(GameTestHelper h) {
        var state=infection("cough:5,dormancy:1,blood_transmission:1");
        state=state.debugElapse(state.incubationMillis());
        h.assertTrue(state.resting() && CbcGcTransmission.contagious(state,0),"rest is not loss of contagion");
        UUID donor=UUID.randomUUID();var level=h.getLevel();var storage=CbcGcImmuneData.get(level);
        var specimen=storage.captureQuantified(donor,List.of(state),Map.of(),System.currentTimeMillis(),6000);
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.parse("minecraft:player"),donor,
                "Rest specimen",0xAA0000,1,Optional.of(specimen)));
        var ref=CbcGcSafeReferences.get(level).prepare(level,tube);var token=CbcGcSafeReferences.token(ref).orElseThrow();
        h.assertTrue(CbcGcRapidTests.detect(level,tube,token).orElseThrow(),"rapid test does not turn falsely negative during rest");
        h.assertValueEqual(CbcGcMolecularAnalysis.measure(level,tube,ref).orElseThrow(),state.molecularUnits(),"quantitative test reports actual frozen load in rest");
        var host=h.spawn(EntityType.COW,2,2,2);store(host,state);
        var collector=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"rest-draw"));
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());CbcGcSyringePathogens.draw(collector,host,syringe,System.currentTimeMillis());
        h.assertFalse(CbcGcSyringePathogens.contents(syringe).isEmpty(),"dormant donor still contributes actual syringe traces");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void livestockRouteRemainsFunctionalDuringRest(GameTestHelper h) {
        var state=infection("livestock_transmission:5,dormancy:1").debugElapse(60*MINUTE);
        h.assertTrue(state.resting(),"livestock fixture is in rest");
        var source=h.spawn(EntityType.COW,2,2,2);var target=h.spawn(EntityType.SHEEP,2,2,2);
        target.setPos(source.getX()+1,source.getY(),source.getZ());store(source,state);
        h.assertTrue(CbcGcLivestockTransmission.attempt(source,target,state,CbcGcLivestockTransmission.Route.AIR,
                source.level().getGameTime()+1000,System.currentTimeMillis(),0)==CbcGcLivestockTransmission.Result.ADDED,
                "real livestock route does not mistake dormancy for finished infection");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void deathAndOfflineReloadDoNotRestartInitialRestOrCycle(GameTestHelper h) {
        var state=infection("cough:5,dormancy:1,cyclic_activity:1");
        state=state.debugElapse(state.incubationMillis()+2*HOUR+35*MINUTE);
        h.assertTrue(state.resting(),"cyclic rest fixture");
        var restored=CbcGcInfection.load(state.save()).orElseThrow().recurAfterDeath(System.currentTimeMillis());
        restored=restored.advance(System.currentTimeMillis()+100*HOUR,0,0).state();
        h.assertTrue(restored.onlineAgeMillis()==state.onlineAgeMillis() && restored.activeAge()==state.activeAge(),"all clocks freeze offline and survive death");
        h.assertTrue(restored.scheduleStartedAtAge()==state.scheduleStartedAtAge(),"schedule origin preserved");
        h.assertFalse(restored.debugElapse(25*MINUTE).resting(),"only remaining cycle rest is waited, not another two hours");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void v4MigrationPreservesDevelopedAgeAndStartsNewScheduleOnlyOnce(GameTestHelper h) {
        var original=infection("cough:5,dormancy:1,cyclic_activity:1");var tag=original.save();
        tag.putInt("Version",4);tag.putLong("OnlineAgeMillis",original.incubationMillis()+2*HOUR);
        tag.remove("ScheduleStartedAtAge");tag.remove("SymptomAgeMillis");
        var migrated=CbcGcInfection.load(tag).orElseThrow();
        h.assertTrue(migrated.activeAge()==2*HOUR && migrated.resting(),"developed symptom age retained, new rest schedule begins at migration");
        var saved=migrated.save();var restored=CbcGcInfection.load(saved).orElseThrow();
        h.assertTrue(restored.save().equals(saved),"v5 reload does not migrate twice");
        h.assertFalse(restored.debugElapse(2*HOUR).resting(),"migrated initial rest eventually ends");
        for(String field:List.of("ScheduleStartedAtAge","SymptomAgeMillis")) {
            var bad=saved.copy();bad.remove(field);h.assertTrue(CbcGcInfection.load(bad).isEmpty(),"malformed v5 field rejected: "+field);
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void attackDueAtRestBoundaryWaitsForWakeWithoutCatchUpBurst(GameTestHelper h) {
        var state=infection("cough:5,cyclic_activity:1");
        state=state.debugElapse(state.incubationMillis()+30*MINUTE-500);
        var tag=state.save();tag.putInt("OnlineTicksUntilCheck",10);state=CbcGcInfection.load(tag).orElseThrow();
        var step=state.advance(System.currentTimeMillis(),20,0);
        h.assertTrue(step.state().resting() && !step.checkDue(),"crossing boundary never starts an attack in rest");
        state=step.state().debugElapse(30*MINUTE-500);
        step=state.advance(System.currentTimeMillis(),1,0);
        h.assertTrue(step.checkDue(),"one pending check resumes after wake");
        h.assertFalse(step.state().advance(System.currentTimeMillis(),0,0).checkDue(),"no replay or offline catch-up");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void restPreventsNewAttacksButDoesNotStripAlreadyRunningEffects(GameTestHelper h) {
        var state=infection("nausea:5,cyclic_activity:1");
        state=state.debugElapse(state.incubationMillis()+30*MINUTE);
        var host=h.spawn(EntityType.COW,2,2,2);store(host,state);
        var check=new CbcGcSymptomCheckEvent(host,state,state.snapshot(0));
        for(int i=0;i<100;i++)CbcGcSimpleSymptoms.onCheck(check);
        h.assertFalse(host.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION),"dormancy cannot start a new nausea attack");
        h.assertTrue(CbcGcSimpleSymptoms.debugApply(host,"nausea",5),"already running effect fixture");
        int duration=host.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration();
        CbcGcInfections.tick(host,System.currentTimeMillis(),20);
        h.assertTrue(host.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION)
                && host.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration()==duration,
                "infection rest does not forcibly remove an already running effect");
        h.succeed();
    }
    private CbcGcRestCycleGameTests() {}
}
