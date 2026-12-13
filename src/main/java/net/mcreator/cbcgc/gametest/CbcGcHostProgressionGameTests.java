package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcHostProgressionGameTests {
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private static final List<Integer> INNATE=List.of(0,1,2,3,4);
    private static CbcGcInfection infection(String modules) {
        return CbcGcInfection.create(UUID.randomUUID(),CbcGcPathogenBlueprint.parse(
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules="+modules).orElseThrow(),System.currentTimeMillis());
    }
    private static void near(GameTestHelper h,double actual,double expected,String message) {
        h.assertTrue(Math.abs(actual-expected)<1e-8,message+": "+actual+" != "+expected);
    }
    private static CbcGcAcquiredImmunity.Exposure exposure(UUID id,long episode,int pair) {
        return new CbcGcAcquiredImmunity.Exposure(id,episode,List.of(0,pair,20,21,22),20,1);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void onlineProgressFreezesAcrossWallClockRestartAndDeath(GameTestHelper h) {
        var original=infection("cough:5").debugElapse(2*HOUR);
        var stepped=original.advance(System.currentTimeMillis()+30*24*HOUR,0).state();
        h.assertTrue(original.onlineAgeMillis()==stepped.onlineAgeMillis(),"offline month does not age infection");
        h.assertTrue(stepped.symptomSeed()==original.symptomSeed(),"individual schedule stable");
        var restored=CbcGcInfection.load(stepped.save()).orElseThrow().recurAfterDeath(System.currentTimeMillis()+31*24*HOUR);
        h.assertTrue(restored.onlineAgeMillis()==original.onlineAgeMillis() && restored.symptomSeed()==original.symptomSeed(),"death/reload preserves age and schedule");
        h.assertTrue(restored.snapshot(Long.MAX_VALUE).phase()==CbcGcDiseaseCourse.Phase.ACTIVE,"no wall expiry");
        var online=restored.advance(System.currentTimeMillis(),20).state();
        h.assertTrue(online.onlineAgeMillis()==restored.onlineAgeMillis()+1000,"one online second advances exactly one second");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyMigrationUsesObservedAgeWithoutAddingOfflineAbsence(GameTestHelper h) {
        var original=infection("fever:3");var tag=original.save();
        tag.putInt("Version",3);tag.putLong("LastObservedAt",original.firstInfectedAt()+MINUTE);
        var migrated=CbcGcInfection.load(tag).orElseThrow();
        h.assertTrue(migrated.onlineAgeMillis()==MINUTE,"legacy last observed course age retained");
        h.assertTrue(migrated.snapshot(System.currentTimeMillis()+100*HOUR).phase()==CbcGcDiseaseCourse.Phase.INCUBATION,"offline absence not invented");
        h.assertTrue(CbcGcInfection.load(migrated.save()).orElseThrow().save().equals(migrated.save()),"migration happens once");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void individualDelaysFollowGlobalPhasesAndNeverModifyBlueprint(GameTestHelper h) {
        var original=infection("cough:5,fever:3,blindness:2,latency:1");
        var beginning=original.debugElapse(original.incubationMillis()+original.latencyMillis());
        h.assertValueEqual(beginning.symptomLevel("cough",0),0,"own delay follows global stages");
        h.assertValueEqual(beginning.symptomLevel("blindness",0),0,"heavy symptom also delayed");
        long coughDelay=CbcGcProgressionRules.delay(beginning.symptomSeed(),0,0,0);
        h.assertValueEqual(beginning.debugElapse(coughDelay+1).symptomLevel("cough",0),1,"first existing level begins immediately after own delay");
        var developed=beginning.debugElapse(2*HOUR);
        h.assertValueEqual(developed.symptomLevel("cough",0),5,"old symptom V reused");
        h.assertValueEqual(developed.symptomLevel("cough",1),0,"full protection may suppress manifestation");
        h.assertValueEqual(developed.blueprint().level("cough"),5,"pathogen itself never downgraded");
        h.assertTrue(developed.symptomLevel("fever",.5)<developed.symptomLevel("fever",0),"host-local expression reduced");
        h.assertTrue(developed.symptomFrequency("cough",.5)<developed.symptomFrequency("cough",0),"immunity also reduces frequency independently");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void strongImmunityClearsInfectionAndRetainsOnlyTemporaryRecovery(GameTestHelper h) {
        var state=infection("cough:5").debugElapse(2*HOUR);
        for(int i=0;i<30*60;i++)state=state.advance(System.currentTimeMillis(),20,.9).state();
        h.assertTrue(state.cleared(),"sustained immune advantage clears infection");
        h.assertValueEqual(state.molecularUnits(),0,"cleared infection has no live load");
        h.assertFalse(CbcGcTransmission.contagious(state,System.currentTimeMillis()),"recovery cannot transmit");
        for(int i=0;i<10*60;i++)state=state.advance(System.currentTimeMillis(),20,.9).state();
        h.assertTrue(state.snapshot(System.currentTimeMillis()).phase()==CbcGcDiseaseCourse.Phase.FINISHED,"residual phase ends online");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void weakImmunityCanLeaveLongLivedCarrierWithoutAutomaticExpiry(GameTestHelper h) {
        var state=infection("cough:1,persistence:5").debugElapse(168*HOUR);
        for(int i=0;i<3600;i++)state=state.advance(System.currentTimeMillis(),20,.5).state();
        h.assertFalse(state.cleared(),"insufficient advantage does not promise a cure");
        h.assertTrue(state.snapshot(System.currentTimeMillis()).phase()==CbcGcDiseaseCourse.Phase.ACTIVE,"no168h or4h auto cure");
        h.assertValueEqual(state.symptomLevel("cough",.5),0,"carrier may have no manifest symptom");
        h.assertTrue(state.molecularUnits()>0,"silent carrier retains measured load");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void acquiredPairsAreWeightedAndShareProtectionWithoutChangingInnateCode(GameTestHelper h) {
        var memory=new CbcGcAcquiredImmunity();var source=exposure(UUID.randomUUID(),10,5);
        memory.tick(INNATE,List.of(source),3*HOUR/2);
        near(h,memory.strengths().get(5),.5,"half learned after1.5hours");
        near(h,memory.protection(INNATE,source.code()),.3,"innate20 plus half of one acquired pair");
        h.assertTrue(memory.code(INNATE).size()==6 && INNATE.equals(List.of(0,1,2,3,4)),"innate list immutable, acquired extension visible");
        near(h,memory.protection(INNATE,List.of(5,6,7,8,9)),.1,"same pair can help against a different code");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void memoryDecaysAfterRecoveryAndLosesExactly45PercentOnDeath(GameTestHelper h) {
        var memory=new CbcGcAcquiredImmunity();var source=exposure(UUID.randomUUID(),10,5);
        memory.tick(INNATE,List.of(source),3*HOUR);
        memory.tick(INNATE,List.of(),15*HOUR);
        near(h,memory.strengths().get(5),.5,"fifteen online hours halves acquired pair");
        memory.death();near(h,memory.strengths().get(5),.275,"death removes45percent, not45points");
        var restored=CbcGcAcquiredImmunity.load(memory.save(),INNATE);
        near(h,restored.strengths().get(5),.275,"weighted strength persisted");
        memory.tick(INNATE,List.of(),0);near(h,memory.strengths().get(5),.275,"offline cannot decay memory");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void weakestPairReplacementIsChosenOnceAndSurvivesReload(GameTestHelper h) {
        var tag=new CompoundTag();var rows=new ListTag();
        for(int id:new int[]{5,6}) {var row=new CompoundTag();row.putInt("Pair",id);row.putDouble("Strength",id==5?.8:.2);rows.add(row);}
        tag.put("Pairs",rows);var memory=CbcGcAcquiredImmunity.load(tag,INNATE);
        var source=exposure(UUID.randomUUID(),123,7);
        memory.tick(INNATE,List.of(source),1000);
        h.assertTrue(memory.strengths().containsKey(5) && memory.strengths().containsKey(7) && !memory.strengths().containsKey(6),"new pair replaces weakest at start");
        double before=memory.strengths().get(7);
        memory=CbcGcAcquiredImmunity.load(memory.save(),INNATE);
        memory.tick(INNATE,List.of(source,exposure(UUID.randomUUID(),456,8)),1000);
        h.assertTrue(memory.strengths().get(7)>before && memory.strengths().size()==2,"ongoing learning not replaced by next tick or competing infection");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void deathCloneWithoutInfectionStillReducesMemoryOnlyOnce(GameTestHelper h) {
        var profile=new com.mojang.authlib.GameProfile(UUID.randomUUID(),"memory-clone");
        var old=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),profile);
        var replacement=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),profile);
        var store=CbcGcImmuneData.get(h.getLevel());var innate=store.playerCode(profile.getId());
        int pair=java.util.stream.IntStream.range(0,25).filter(id->!innate.contains(id)).findFirst().orElseThrow();
        var source=new CbcGcAcquiredImmunity.Exposure(UUID.randomUUID(),1,List.of(pair),20,1);
        store.acquired(profile.getId()).tick(innate,List.of(source),3*HOUR);
        CbcGcInfections.transferOnClone(old,replacement,true,System.currentTimeMillis());
        near(h,store.acquired(profile.getId()).strengths().get(pair),.55,"any death removes45percent even without infection");
        CbcGcInfections.transferOnClone(old,replacement,true,System.currentTimeMillis());
        near(h,store.acquired(profile.getId()).strengths().get(pair),.55,"duplicate clone never repeats loss");
        h.assertValueEqual(replacement.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE),18000,"grace follows any death");
        CbcGcInfections.tick(replacement,System.currentTimeMillis()+100*HOUR,0);
        h.assertValueEqual(replacement.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE),18000,"offline grace not consumed");
        CbcGcInfections.tick(replacement,System.currentTimeMillis(),20);
        h.assertValueEqual(replacement.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE),17980,"online grace advances without infection");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void gracePreventsOnlyDiseaseLethalityAndExpiresWithoutAutomaticDeath(GameTestHelper h) {
        var entity=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);
        entity.getPersistentData().putInt(CbcGcInfections.DEATH_GRACE,20);entity.setHealth(2);
        entity.hurt(CbcGcDamageTypes.symptom(h.getLevel(),CbcGcDamageTypes.CRITICAL_EXHAUSTION),100);
        h.assertTrue(entity.isAlive() && entity.getHealth()>=1,"symptom damage nonlethal during grace");
        h.assertFalse(CbcGcInfectionDeathProtection.protectedFrom(entity,h.getLevel().damageSources().generic()),"external damage unaffected");
        entity.getPersistentData().putInt(CbcGcInfections.DEATH_GRACE,0);
        h.assertTrue(entity.isAlive(),"grace expiry itself never kills");
        h.assertFalse(CbcGcInfectionDeathProtection.protectedFrom(entity,CbcGcDamageTypes.bleeding(h.getLevel())),"disease lethality allowed after grace");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void liveMemoryPersistsWithoutRewritingSampleArchive(GameTestHelper h) throws java.io.IOException {
        var folder=java.nio.file.Files.createTempDirectory(java.nio.file.Path.of("."),"cbc-gc-memory-");
        try {
            var lookup=h.getLevel().registryAccess();
            var fixer=net.minecraft.util.datafix.DataFixers.getDataFixer();
            var storage=new net.minecraft.world.level.storage.DimensionDataStorage(folder.toFile(),fixer,lookup);
            var patient=UUID.randomUUID();
            var legacy=CbcGcImmuneData.load(new CompoundTag(),lookup);
            var innate=legacy.playerCode(patient);
            int pair=java.util.stream.IntStream.range(0,CbcGcImmuneCodes.PAIR_COUNT).filter(i->!innate.contains(i)).findFirst().orElseThrow();
            legacy.acquired(patient).tick(innate,List.of(new CbcGcAcquiredImmunity.Exposure(UUID.randomUUID(),1,List.of(pair),0,1)),3*HOUR);
            var sample=legacy.capture(patient,List.of());
            storage.set("cbc_gc_immune_codes",legacy);
            storage.save();
            // NeoForge queues compressed SavedData writes. Reopen only after the atomic rename.
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            storage=new net.minecraft.world.level.storage.DimensionDataStorage(folder.toFile(),fixer,lookup);
            var store=CbcGcImmuneData.open(storage);
            double previous=store.acquired(patient).strengths().get(pair);
            store.death(patient);
            h.assertFalse(store.isDirty(),"memory-only change leaves the archive clean");
            storage.save();
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var reopened=CbcGcImmuneData.open(new net.minecraft.world.level.storage.DimensionDataStorage(folder.toFile(),fixer,lookup));
            near(h,reopened.acquired(patient).strengths().get(pair),previous*.55,"latest memory overrides the legacy copy");
            h.assertTrue(reopened.snapshot(sample).orElseThrow().donor().equals(patient),"old specimen still resolves");
        } finally {
            java.nio.file.Files.deleteIfExists(folder.resolve("cbc_gc_live_memory.dat"));
            java.nio.file.Files.deleteIfExists(folder.resolve("cbc_gc_immune_codes.dat"));
            java.nio.file.Files.deleteIfExists(folder);
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void acquiredWorldDataAndFrozenBloodSurviveReloadWithoutRetroactiveChanges(GameTestHelper h) {
        UUID patient=UUID.randomUUID(),strain=UUID.randomUUID();
        var root=new CompoundTag();var people=new ListTag();var person=new CompoundTag();
        person.putUUID("Id",patient);person.putIntArray("Code",INNATE);people.add(person);root.put("Players",people);
        var strains=new ListTag();var definition=new CompoundTag();
        definition.putUUID("Id",strain);definition.putIntArray("Code",List.of(0,5,20,21,22));strains.add(definition);root.put("Strains",strains);
        var store=CbcGcImmuneData.load(root,h.getLevel().registryAccess());
        var before=store.capture(patient,List.of(strain));
        store.acquired(patient).tick(INNATE,List.of(exposure(strain,1,5)),3*HOUR/2);
        var after=store.capture(patient,List.of(strain));
        near(h,store.protection(patient,strain),.3,"weighted acquired response used by actual world storage");
        var restored=CbcGcImmuneData.load(store.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        near(h,restored.protection(patient,strain),.3,"weighted protection persisted in SavedData");
        h.assertValueEqual(restored.snapshot(before).orElseThrow().protections().get(strain),20,"old blood never retroactively gains memory");
        h.assertValueEqual(restored.snapshot(after).orElseThrow().protections().get(strain),30,"new blood captures weighted response");
        h.assertTrue(restored.snapshot(after).orElseThrow().immuneCode().contains(5),"new public code includes acquired pair");
        h.assertTrue(restored.playerCode(patient).equals(INNATE),"innate code stays unchanged");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void recoveringStatePersistsAndDoesNotContaminateFreshQuantitativeBlood(GameTestHelper h) {
        var original=infection("cough:5").debugElapse(3*HOUR).advance(System.currentTimeMillis(),20,.5).state();
        var saved=original.save();saved.putDouble("Clearance",.99999);
        var terminal=CbcGcInfection.load(saved).orElseThrow().advance(System.currentTimeMillis(),20,.5).state();
        h.assertTrue(terminal.cleared() && terminal.recoveryMillis()>0,"infection eliminated, residual phase remains");
        var restored=CbcGcInfection.load(terminal.save()).orElseThrow();
        h.assertTrue(restored.recoveryMillis()==terminal.recoveryMillis(),"recovery duration survives reload");
        h.assertTrue(restored.advance(System.currentTimeMillis()+100*HOUR,0,.5).state().recoveryMillis()==restored.recoveryMillis(),
                "offline time does not consume recovery");
        var store=CbcGcImmuneData.get(h.getLevel());var donor=UUID.randomUUID();
        var specimen=store.captureQuantified(donor,List.of(restored),Map.of(),System.currentTimeMillis(),6000);
        h.assertTrue(store.snapshot(specimen).orElseThrow().strains().isEmpty(),"residual symptoms do not produce positive blood");
        int previous=restored.symptomLevel("cough",.5);
        for(int i=0;i<600;i++) {
            restored=restored.advance(System.currentTimeMillis(),20,.5).state();
            int current=restored.symptomLevel("cough",.5);h.assertTrue(current<=previous,"recovery cannot create or strengthen a symptom");previous=current;
        }
        h.assertValueEqual(previous,0,"residual symptom gone after recovery");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void malformedNewProgressionFieldsAreRejectedWithoutDiscardingValidLegacy(GameTestHelper h) {
        var original=infection("fever:2");
        for(String key:List.of("OnlineAgeMillis","SymptomSeed","Burden","Clearance","RecoveryMillis","SymptomLevels")) {
            var bad=original.save();bad.remove(key);
            h.assertTrue(CbcGcInfection.load(bad).isEmpty(),"v4 missing field rejected: "+key);
        }
        var invalid=original.save();invalid.putDouble("Burden",Double.NaN);
        h.assertTrue(CbcGcInfection.load(invalid).isEmpty(),"nonfinite load rejected");
        invalid=original.save();invalid.putLong("OnlineAgeMillis",-1);
        h.assertTrue(CbcGcInfection.load(invalid).isEmpty(),"negative online age rejected");
        var legacy=original.save();legacy.putInt("Version",3);legacy.remove("OnlineAgeMillis");
        h.assertTrue(CbcGcInfection.load(legacy).isPresent(),"old version does not require nonexistent online fields");
        h.succeed();
    }
    private CbcGcHostProgressionGameTests() {}
}
