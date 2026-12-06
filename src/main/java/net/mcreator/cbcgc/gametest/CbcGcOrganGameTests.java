package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcOrganGameTests {
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private static CbcGcInfection infection(String modules) {
        return CbcGcInfection.create(UUID.randomUUID(),CbcGcPathogenBlueprint.parse(
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules="+modules).orElseThrow(),System.currentTimeMillis());
    }
    private static CbcGcInfection active(String modules) {
        var state=infection(modules);return state.debugElapse(state.incubationMillis()+3*HOUR);
    }
    private static void store(net.minecraft.world.entity.LivingEntity host,CbcGcInfection infection) {
        var list=new ListTag();list.add(infection.save());host.getPersistentData().put(CbcGcInfections.KEY,list);
    }
    private static void injured(net.minecraft.world.entity.LivingEntity host) {
        host.getPersistentData().put(CbcGcOrgans.KEY,CbcGcOrgans.save(Map.of(
                CbcGcOrganRules.System.RESPIRATORY,new CbcGcOrganRules.State(.4,.2))));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organsDoNotInventPriorDamageForLegacyOrHealthyHosts(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);var data=CbcGcOrgans.snapshot(host,List.of());
        h.assertValueEqual(data.getList("Systems",Tag.TAG_COMPOUND).size(),6,"all six systems shown without persisted state");
        h.assertFalse(host.getPersistentData().contains(CbcGcOrgans.KEY),"view is read only");
        for(int i=0;i<6;i++)h.assertTrue(data.getList("Systems",Tag.TAG_COMPOUND).getCompound(i).getDouble("Function")==1,"initial function 100%");
        CbcGcInfections.tick(host,System.currentTimeMillis()+100*HOUR,20);
        h.assertFalse(host.getPersistentData().contains(CbcGcOrgans.KEY),"healthy host does not accumulate empty NBT");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void actualInfectionTickUpdatesOrgansWithoutExtraDamageOrDebuffs(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);store(host,active("respiratory_distress:5"));
        float health=host.getHealth();int effects=host.getActiveEffects().size();
        CbcGcInfections.tick(host,System.currentTimeMillis(),20);
        var state=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY)).get(CbcGcOrganRules.System.RESPIRATORY);
        h.assertTrue(state.disruption()>0 && state.damage()>0,"real server infection tick connected");
        h.assertTrue(host.getHealth()==health && host.getActiveEffects().size()==effects,"model does not add combat damage or potion penalties");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void mildSymptomsOnlyDisruptWhileHeavyLocalLevelsCanInjure(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);
        var mild=CbcGcOrgans.pressure(host,List.of(active("cough:5")));
        h.assertTrue(mild.get(CbcGcOrganRules.System.RESPIRATORY).functional()>0
                && mild.get(CbcGcOrganRules.System.RESPIRATORY).damaging()==0,"cough cannot injure by itself");
        var low=CbcGcOrgans.pressure(host,List.of(active("respiratory_distress:2")));
        h.assertTrue(low.get(CbcGcOrganRules.System.RESPIRATORY).damaging()==0,"local I-II never injures");
        var heavy=CbcGcOrgans.pressure(host,List.of(active("respiratory_distress:5")));
        h.assertTrue(heavy.get(CbcGcOrganRules.System.RESPIRATORY).damaging()>0,"strong manifested local symptom can injure");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void sameSymptomAcrossStrainsUsesMaximumNotRepeatedMultiplication(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);var a=active("cough:5");var b=active("cough:5");
        var one=CbcGcOrgans.pressure(host,List.of(a));var two=CbcGcOrgans.pressure(host,List.of(a,b));
        h.assertTrue(one.equals(two),"same symptom from independent strains does not double pressure");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void restAndGlobalStagesDoNotCreateOrganPressure(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);var early=infection("respiratory_distress:5,dormancy:1");
        var rest=early.debugElapse(early.incubationMillis()+HOUR);
        for(var state:List.of(early,rest)) {
            var pressure=CbcGcOrgans.pressure(host,List.of(state));
            h.assertTrue(pressure.values().stream().allMatch(p->p.functional()==0 && p.damaging()==0),"no unmanifested/rest pressure");
        }
        injured(host);var before=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY)).get(CbcGcOrganRules.System.RESPIRATORY);
        CbcGcOrgans.tick(host,List.of(rest),20);
        var after=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY)).get(CbcGcOrganRules.System.RESPIRATORY);
        h.assertTrue(after.disruption()<before.disruption() && after.damage()<before.damage(),"rest allows reversible recovery");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organsRecoverAfterInfectionIsClearedAndOfflineDoesNotHeal(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);injured(host);store(host,active("respiratory_distress:5"));
        CbcGcInfections.clear(host,null,System.currentTimeMillis());
        var before=host.getPersistentData().getCompound(CbcGcOrgans.KEY).copy();
        CbcGcInfections.tick(host,System.currentTimeMillis()+100*HOUR,0);
        h.assertTrue(before.equals(host.getPersistentData().getCompound(CbcGcOrgans.KEY)),"offline/debug zero tick cannot heal organs");
        CbcGcInfections.tick(host,System.currentTimeMillis()+100*HOUR,20);
        var after=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY)).get(CbcGcOrganRules.System.RESPIRATORY);
        h.assertTrue(after.disruption()<.4 && after.damage()<.2,"recovery still ticks with empty infection list");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organsPersistByStableIdAndClonePreservesThemOnlyOnce(GameTestHelper h) {
        var original=h.spawn(EntityType.COW,2,2,2);var replacement=h.spawn(EntityType.COW,3,2,2);
        injured(original);var expected=original.getPersistentData().getCompound(CbcGcOrgans.KEY).copy();
        var loaded=CbcGcOrgans.load(expected);h.assertTrue(CbcGcOrgans.save(loaded).equals(expected),"state roundtrip by ids");
        CbcGcInfections.transferOnClone(original,replacement,true,System.currentTimeMillis());
        h.assertTrue(expected.equals(replacement.getPersistentData().getCompound(CbcGcOrgans.KEY)),"death does not instantly heal or add damage");
        h.assertFalse(original.getPersistentData().contains(CbcGcOrgans.KEY),"source transferred once");
        CbcGcInfections.transferOnClone(original,replacement,true,System.currentTimeMillis());
        h.assertTrue(expected.equals(replacement.getPersistentData().getCompound(CbcGcOrgans.KEY)),"duplicate clone cannot erase state");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organSnapshotAndPacketAreDetachedFromPersistentData(GameTestHelper h) {
        var host=h.spawn(EntityType.COW,2,2,2);injured(host);var before=host.getPersistentData().getCompound(CbcGcOrgans.KEY).copy();
        var snapshot=CbcGcProgressionDebug.capture(host,System.currentTimeMillis());
        h.assertTrue(snapshot.getCompound("Organs").getList("Systems",Tag.TAG_COMPOUND).size()==6,"debug payload carries six host systems");
        snapshot.getCompound("Organs").getList("Systems",Tag.TAG_COMPOUND).getCompound(0).putDouble("Damage",1);
        h.assertTrue(before.equals(host.getPersistentData().getCompound(CbcGcOrgans.KEY)),"modifying detached snapshot cannot alter host");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void malformedOrganDataCannotIntroduceNanOrAliasAnOrgan(GameTestHelper h) {
        var tag=new CompoundTag();tag.putInt("Version",1);var rows=new ListTag();
        for(String id:List.of("respiratory","kidneys","unknown")) {
            var row=new CompoundTag();row.putString("Id",id);row.putDouble("Disruption",Double.NaN);row.putDouble("Damage",.2);rows.add(row);
        }
        tag.put("Systems",rows);h.assertTrue(CbcGcOrgans.load(tag).isEmpty(),"nonfinite/unknown systems rejected");
        tag.putInt("Version",99);h.assertTrue(CbcGcOrgans.load(tag).isEmpty(),"unknown version not interpreted");
        h.succeed();
    }
    private CbcGcOrganGameTests() {}
}
