package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcOrganEffectGameTests {
    private static FakePlayer player(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"organ-effects"));
        p.setGameMode(GameType.SURVIVAL);return p;
    }
    private static void set(net.minecraft.world.entity.LivingEntity p,CbcGcOrganRules.System organ,int preset) {
        var states=CbcGcOrgans.load(p.getPersistentData().getCompound(CbcGcOrgans.KEY));
        states.put(organ,CbcGcOrganEffectRules.preset(preset));p.getPersistentData().put(CbcGcOrgans.KEY,CbcGcOrgans.save(states));
        CbcGcOrganEffects.apply(p,0,false);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void cardiacMaximumClampsButNeverDealsDamageOrHealsOnRecovery(GameTestHelper h) {
        var p=player(h);p.setHealth(20);set(p,CbcGcOrganRules.System.CIRCULATORY,3);
        h.assertTrue(p.getMaxHealth()==10 && p.getHealth()==10 && p.isAlive(),"maximum reduced without lethal damage");
        set(p,CbcGcOrganRules.System.CIRCULATORY,0);
        h.assertTrue(p.getMaxHealth()==20 && p.getHealth()==10,"maximum restores without refilling hearts");
        p.setHealth(.5F);set(p,CbcGcOrganRules.System.CIRCULATORY,4);
        h.assertTrue(p.isAlive() && p.getHealth()==.5F,"low-health host is never damaged by maximum clamp");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organHealthModifierPreservesOtherModsAndDoesNotStack(GameTestHelper h) {
        var p=player(h);var attr=p.getAttribute(Attributes.MAX_HEALTH);
        var other=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_test_other_health");
        attr.addTransientModifier(new AttributeModifier(other,10,AttributeModifier.Operation.ADD_VALUE));
        set(p,CbcGcOrganRules.System.CIRCULATORY,2);
        for(int i=0;i<20;i++)CbcGcOrganEffects.apply(p,0,false);
        h.assertTrue(Math.abs(p.getMaxHealth()-21)<1e-5,"one proportional modifier, not cumulative subtraction");
        set(p,CbcGcOrganRules.System.CIRCULATORY,0);
        h.assertTrue(p.getMaxHealth()==30 && attr.getModifier(other)!=null,"only our modifier removed");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void actualFoodConsumptionUsesFractionalNutritionAndReducedSaturation(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.DIGESTIVE,1);
        var food=p.getFoodData();food.setFoodLevel(0);food.setSaturation(0);
        var properties=new FoodProperties.Builder().nutrition(1).saturationModifier(.5F).build();
        for(int i=0;i<10;i++)p.eat(h.getLevel(),new ItemStack(Items.BREAD),properties);
        h.assertValueEqual(food.getFoodLevel(),9,"real Player.eat path keeps nine of ten nutrition points");
        h.assertTrue(food.getSaturationLevel()<=9 && food.getSaturationLevel()>0,"saturation scaled and bounded independently");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void naturalRegenerationIsScaledButDirectHealingIsUnchanged(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.CIRCULATORY,2);p.setHealth(5);
        p.getFoodData().setFoodLevel(18);p.getFoodData().setSaturation(0);
        for(int i=0;i<80;i++)p.getFoodData().tick(p);
        h.assertTrue(Math.abs(p.getHealth()-5.5)<1e-5,"real FoodData natural regeneration is half strength");
        p.heal(2);h.assertTrue(Math.abs(p.getHealth()-7.5)<1e-5,"non-natural healing untouched");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void liverTraumaNeedsAppliedDamageAndDoesNotStack(GameTestHelper h) {
        var p=player(h);
        var liver=CbcGcOrganRules.System.LIVER;
        var mining=p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        double before=mining.getValue();
        set(p,liver,2);
        CbcGcThinSkin.processAppliedDamage(p,0,4,.1,true);
        CbcGcThinSkin.processAppliedDamage(p,1,0,.1,true);
        CbcGcThinSkin.processAppliedDamage(p,4,0,.1,false);
        CbcGcThinSkin.processAppliedDamage(p,4,0,.3,true);
        h.assertFalse(p.getPersistentData().contains(CbcGcThinSkin.UNTIL),"no absorption, small wound, internal damage or failed roll");
        CbcGcThinSkin.processAppliedDamage(p,2,0,.1,true);
        long end=p.getPersistentData().getLong(CbcGcThinSkin.UNTIL);
        h.assertTrue(end==p.level().getGameTime()+140 && mining.getValue()==before*.75,"bleed without infection and slower mining");
        set(p,liver,3);
        CbcGcThinSkin.processAppliedDamage(p,4,0,.1,true);
        h.assertTrue(p.getPersistentData().getLong(CbcGcThinSkin.UNTIL)==end,"wound not extended by new hit");
        h.assertTrue(CbcGcTreatment.use(p,CbcGcTreatment.Aid.DRESSING),"dressing stops liver bleed");
        CbcGcThinSkin.processAppliedDamage(p,4,0,.1,true);
        h.assertFalse(p.getPersistentData().contains(CbcGcThinSkin.UNTIL),"wound cooldown retained");
        set(p,liver,0);
        h.assertTrue(mining.getValue()==before,"mining returns to normal");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void renalPenaltyReversesAndCrisesRespectGrace(GameTestHelper h) {
        var p=player(h);
        var kidneys=CbcGcOrganRules.System.KIDNEYS;
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        double before=speed.getValue();
        set(p,kidneys,3);
        for(int i=0;i<10;i++)CbcGcOrganEffects.apply(p,1,false);
        h.assertTrue(Math.abs(speed.getValue()/before-.78)<1e-6 && CbcGcOrganEffects.regeneration(p,1)==.1F,
                "renal mobility and regeneration penalties do not stack per tick");
        set(p,kidneys,0);
        h.assertTrue(speed.getValue()==before && CbcGcOrganEffects.regeneration(p,1)==1,"renal penalties removed");
        for(var system:List.of(kidneys,CbcGcOrganRules.System.LIVER)) {
            var host=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);
            host.getPersistentData().putInt(CbcGcInfections.DEATH_GRACE,20);
            set(host,system,4);
            h.assertFalse(CbcGcOrganCrises.active(host,system),"no new crisis during grace");
            host.getPersistentData().remove(CbcGcInfections.DEATH_GRACE);
            float hp=host.getHealth();
            int seconds=system==kidneys?8:10;
            for(int i=1;i<seconds;i++)CbcGcOrganCrises.tick(host,20);
            h.assertTrue(host.getHealth()==hp,"no premature damage");
            CbcGcOrganCrises.tick(host,20);
            h.assertTrue(host.getHealth()==hp-1 && CbcGcOrganCrises.active(host,system),"timed organ damage "+system);
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void serverStaminaExhaustionAndRecoveryWorkWithoutAnActiveInfection(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.RESPIRATORY,3);
        for(int i=0;i<40;i++){p.setSprinting(true);CbcGcOrganEffects.apply(p,1,false);}
        h.assertTrue(CbcGcOrganEffects.sprintBlocked(p) && !p.isSprinting(),"two seconds exhausts stamina on server");
        for(int i=0;i<121;i++){p.setSprinting(false);CbcGcOrganEffects.apply(p,1,false);}
        h.assertTrue(CbcGcOrganEffects.sprintBlocked(p),"still locked below forty percent after delay");
        CbcGcOrganEffects.apply(p,1,false);
        h.assertFalse(CbcGcOrganEffects.sprintBlocked(p),"unlocks at forty percent");
        set(p,CbcGcOrganRules.System.RESPIRATORY,0);
        h.assertTrue(CbcGcOrganEffects.stamina(p)==1 && CbcGcOrganEffects.tier(p,CbcGcOrganRules.System.RESPIRATORY)==0,"healthy has no stamina restriction");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void debugButtonsValidateToolWatchPermissionsIdsAndDistance(GameTestHelper h) {
        var p=player(h);p.setGameMode(GameType.CREATIVE);
        var target=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);p.setPos(target.getX(),target.getY(),target.getZ());
        h.assertFalse(CbcGcOrganDebug.apply(p,target,"respiratory",3),"no held tool");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.PROGRESSION_DEBUG.get()));
        h.assertFalse(CbcGcOrganDebug.apply(p,target,"respiratory",3),"no watched target");
        p.getPersistentData().putUUID("cbc_gc_progression_debug_watch",target.getUUID());
        h.assertFalse(CbcGcOrganDebug.apply(p,target,"unknown",3),"unknown id");
        h.assertFalse(CbcGcOrganDebug.apply(p,target,"respiratory",99),"untrusted preset");
        h.assertTrue(CbcGcOrganDebug.apply(p,target,"respiratory",3),"authorized actual organ preset");
        var state=CbcGcOrgans.load(target.getPersistentData().getCompound(CbcGcOrgans.KEY));
        h.assertTrue(state.size()==1 && state.get(CbcGcOrganRules.System.RESPIRATORY).damage()==.875,"only chosen organ changed");
        target.setPos(target.getX()+100,target.getY(),target.getZ());
        h.assertFalse(CbcGcOrganDebug.apply(p,target,"respiratory",0),"out of range cannot reset another host");
        p.setGameMode(GameType.SPECTATOR);
        h.assertFalse(CbcGcOrganDebug.apply(p,p,"respiratory",3),"spectators denied");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void effectsClonePreservesStaminaLockAndNutritionFractionWithoutReplay(GameTestHelper h) {
        var a=player(h);var b=player(h);set(a,CbcGcOrganRules.System.RESPIRATORY,2);
        var effects=a.getPersistentData().getCompound(CbcGcOrganEffects.KEY);effects.putDouble("Stamina",.1);effects.putBoolean("Locked",true);
        a.getPersistentData().putDouble(CbcGcOrganEffects.FOOD_REMAINDER,.75);
        CbcGcInfections.transferOnClone(a,b,true,System.currentTimeMillis());
        h.assertTrue(CbcGcOrganEffects.sprintBlocked(b) && CbcGcOrganEffects.stamina(b)==.1,"locked reserve transferred");
        h.assertTrue(b.getPersistentData().getDouble(CbcGcOrganEffects.FOOD_REMAINDER)==.75,"food fraction transferred");
        CbcGcInfections.transferOnClone(a,b,true,System.currentTimeMillis());
        h.assertTrue(CbcGcOrganEffects.stamina(b)==.1,"repeat clone cannot reset reserve");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void debugAndGameplayPacketsRoundTripWithoutSecretCodes(GameTestHelper h) {
        var buffer=io.netty.buffer.Unpooled.buffer();
        try {
            var state=new CbcGcOrganStatePayload(1,2,3,1,.25,true,7);
            CbcGcOrganStatePayload.STREAM_CODEC.encode(buffer,state);
            h.assertTrue(CbcGcOrganStatePayload.STREAM_CODEC.decode(buffer).equals(state),"own-player state packet");
            var action=new CbcGcOrganDebugAction(12,"respiratory",4);
            CbcGcOrganDebugAction.STREAM_CODEC.encode(buffer,action);
            h.assertTrue(CbcGcOrganDebugAction.STREAM_CODEC.decode(buffer).equals(action),"bounded action codec");
        }finally{buffer.release();}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void jumpsDrainImmediatelyAndExhaustionUsesOnlyOurSpeedModifier(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.RESPIRATORY,3);
        for(int i=0;i<5;i++)p.jumpFromGround();
        h.assertTrue(CbcGcOrganEffects.stamina(p)==0 && CbcGcOrganEffects.sprintBlocked(p),"actual jump event consumes twenty percent");
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        h.assertTrue(speed.getModifier(CbcGcOrganEffects.SLOW_ID)!=null,"server slowdown present");
        for(int i=0;i<10;i++)CbcGcOrganEffects.apply(p,1,false);
        h.assertTrue(CbcGcOrganEffects.stamina(p)==0,"half-second recovery delay");
        set(p,CbcGcOrganRules.System.RESPIRATORY,0);
        h.assertTrue(speed.getModifier(CbcGcOrganEffects.SLOW_ID)==null,"healthy clears own modifier");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fullRespiratoryInjuryLatchesBeforeRepairAndMedicineStopsIt(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.RESPIRATORY,4);
        h.assertTrue(CbcGcOrganCrises.active(p,CbcGcOrganRules.System.RESPIRATORY),"full injury begins crisis");
        CbcGcOrgans.tick(p,List.of(),20);
        h.assertTrue(CbcGcOrgans.load(p.getPersistentData().getCompound(CbcGcOrgans.KEY)).get(CbcGcOrganRules.System.RESPIRATORY).damage()==1,"active crisis does not passively repair");
        // NeoForge FakePlayer is intentionally invulnerable; real damage is checked on a living host.
        var host=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);
        set(host,CbcGcOrganRules.System.RESPIRATORY,4);
        float health=host.getHealth();CbcGcOrganCrises.tick(host,20);
        h.assertTrue(host.getHealth()<health,"periodic respiratory damage");
        var medicine=new ItemStack(CbcGcModItems.RESPIRATORY_KIT.get());p.setItemInHand(InteractionHand.MAIN_HAND,medicine);
        medicine.getItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);
        h.assertTrue(medicine.isEmpty() && !CbcGcOrganCrises.active(p,CbcGcOrganRules.System.RESPIRATORY),"first aid kit consumed and stops crisis");
        var row=CbcGcOrganCrises.snapshot(p).getCompound("respiratory");
        h.assertValueEqual(row.getInt("Cooldown"),12000,"ten online minutes");
        h.assertTrue(CbcGcOrgans.load(p.getPersistentData().getCompound(CbcGcOrgans.KEY)).get(CbcGcOrganRules.System.RESPIRATORY).damage()==.875,"medicine reduces injury");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void supportKitsTreatOnlyTheirOwnCrisis(GameTestHelper h) {
        var p=player(h);
        var kit=new ItemStack(CbcGcModItems.EMERGENCY_STABILIZER.get());
        p.setItemInHand(InteractionHand.OFF_HAND,kit);
        kit.getItem().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertFalse(kit.isEmpty(),"healthy player keeps kit");
        set(p,CbcGcOrganRules.System.NERVOUS,4);
        kit.getItem().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertFalse(kit.isEmpty(),"neural crisis alone does not consume kit");
        set(p,CbcGcOrganRules.System.CIRCULATORY,4);
        set(p,CbcGcOrganRules.System.RESPIRATORY,4);
        kit.getItem().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertFalse(kit.isEmpty(),"dressing kit cannot treat organ crises");
        var cardiac=new ItemStack(CbcGcModItems.CARDIAC_KIT.get());
        p.setItemInHand(InteractionHand.OFF_HAND,cardiac);
        cardiac.getItem().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(cardiac.isEmpty() && !CbcGcOrganCrises.active(p,CbcGcOrganRules.System.CIRCULATORY)
                && CbcGcOrganCrises.active(p,CbcGcOrganRules.System.RESPIRATORY),"cardiac rescue leaves breathing crisis");
        var breathing=new ItemStack(CbcGcModItems.RESPIRATORY_KIT.get());
        p.setItemInHand(InteractionHand.OFF_HAND,breathing);
        breathing.getItem().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(breathing.isEmpty() && !CbcGcOrganCrises.active(p,CbcGcOrganRules.System.RESPIRATORY),"separate respiratory rescue");
        h.assertTrue(CbcGcOrganCrises.active(p,CbcGcOrganRules.System.NERVOUS),"neural crisis remains");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void cardiacCrisisPersistsUntilStabilizedAndCooldownExpiresOnline(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.CIRCULATORY,4);
        var host=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);
        set(host,CbcGcOrganRules.System.CIRCULATORY,4);
        float health=host.getHealth();CbcGcOrganCrises.tick(host,20);
        h.assertTrue(host.getHealth()<health,"cardiac crisis causes damage");
        h.assertTrue(CbcGcOrganCrises.stabilize(p,CbcGcOrganRules.System.CIRCULATORY),"cardiac rescue");
        set(p,CbcGcOrganRules.System.CIRCULATORY,4);
        h.assertFalse(CbcGcOrganCrises.active(p,CbcGcOrganRules.System.CIRCULATORY),"full injury cannot bypass rescue cooldown");
        for(int i=0;i<600;i++)CbcGcOrganCrises.tick(p,20);
        h.assertFalse(CbcGcOrganCrises.active(p,CbcGcOrganRules.System.CIRCULATORY),"cooldown itself finishes before next onset");
        CbcGcOrganCrises.tick(p,1);
        h.assertTrue(CbcGcOrganCrises.active(p,CbcGcOrganRules.System.CIRCULATORY),"crisis returns at full injury after cooldown");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void terminalNeurologicalAttackFinishesBeforeDeathAndCannotBeStabilized(GameTestHelper h) {
        var p=player(h);set(p,CbcGcOrganRules.System.NERVOUS,4);
        h.assertTrue(CbcGcNeurologicalSymptoms.active(p),"uses neurological symptom attack");
        h.assertFalse(CbcGcOrganCrises.stabilize(p,CbcGcOrganRules.System.NERVOUS),"no neural rescue");
        var host=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);
        set(host,CbcGcOrganRules.System.NERVOUS,4);
        for(int i=0;i<3;i++)CbcGcOrganCrises.tick(host,20);
        CbcGcOrganCrises.tick(host,19);h.assertTrue(host.isAlive(),"alive before attack end");
        CbcGcOrganCrises.tick(host,1);h.assertFalse(host.isAlive(),"death at attack end");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void crisisGraceAndClonePreserveCooldownWithoutReplayingAttack(GameTestHelper h) {
        var p=player(h);p.getPersistentData().putInt(CbcGcInfections.DEATH_GRACE,18000);
        set(p,CbcGcOrganRules.System.NERVOUS,4);set(p,CbcGcOrganRules.System.CIRCULATORY,4);
        CbcGcOrganCrises.tick(p,20);
        h.assertFalse(CbcGcNeurologicalSymptoms.active(p) || CbcGcOrganCrises.active(p,CbcGcOrganRules.System.CIRCULATORY),"respawn protection blocks onset");
        p.getPersistentData().remove(CbcGcInfections.DEATH_GRACE);
        CbcGcOrganCrises.tick(p,0);CbcGcOrganCrises.stabilize(p,CbcGcOrganRules.System.CIRCULATORY);
        var replacement=player(h);CbcGcInfections.transferOnClone(p,replacement,true,System.currentTimeMillis());
        h.assertFalse(CbcGcOrganCrises.active(replacement,CbcGcOrganRules.System.NERVOUS),"death does not replay terminal attack");
        h.assertValueEqual(CbcGcOrganCrises.snapshot(replacement).getCompound("circulatory").getInt("Cooldown"),12000,"cooldown persists across death");
        h.succeed();
    }
    private CbcGcOrganEffectGameTests() {}
}
