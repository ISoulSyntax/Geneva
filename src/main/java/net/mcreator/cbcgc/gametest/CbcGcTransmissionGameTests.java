package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.server.level.ServerPlayer;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcTransmissionGameTests {
    private static final String BODY="chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=";
    private static CbcGcBioTrace trace(String modules){return new CbcGcBioTrace(java.util.UUID.randomUUID(),BODY+modules,Long.MAX_VALUE);}
    private static void near(GameTestHelper h,double a,double b,String message){h.assertTrue(Math.abs(a-b)<.0001,message+": "+a+" != "+b);}
    private static ServerPlayer player(GameTestHelper h) {
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"routes"));
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);return p;
    }
    private static CbcGcInfection carrier(LivingEntity target,CbcGcBioTrace trace,long now) {
        var infection=CbcGcInfection.create(trace.strain(),trace.blueprint(),now)
                .debugElapse(trace.blueprint().stats().incubationMinutes()*60_000L+1000);
        var list=new ListTag();list.add(infection.save());target.getPersistentData().put(CbcGcInfections.KEY,list);return infection;
    }
    private static CbcGcTransmission.Result accumulate(LivingEntity target,CbcGcBioTrace trace,CbcGcTransmission.Route route,double roll,long now) {
        CbcGcTransmission.Result result=null;
        for(int second=0;second<=10;second++)result=CbcGcTransmission.dose(target,trace,route,1,true,second*20,now,roll);
        return result;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void immuneProtectionAffectsOnlyRegisteredStrainsAndPlayers(GameTestHelper h) {
        var target=player(h);var immune=CbcGcImmuneData.get(h.getLevel());var trace=trace("blood_transmission:1");
        long now=System.currentTimeMillis();
        h.assertTrue(CbcGcImmuneData.infectionMultiplier(target,trace.strain())==1.0,"old strain has no new protection");
        immune.registerNewStrain(trace.strain());
        double multiplier=CbcGcImmuneData.infectionMultiplier(target,trace.strain());
        double expected=1.0-CbcGcImmuneCodes.protectionPercent(immune.playerCode(target.getUUID()),immune.strainCode(trace.strain()).orElseThrow())/100.0;
        near(h,multiplier,expected,"correct protection without position dependence");
        h.assertTrue(CbcGcTransmission.immediate(target,trace,.8,now,.8*multiplier)==CbcGcTransmission.Result.FAILED_CHANCE,
                "roll at reduced chance boundary fails");
        var mob=h.spawn(EntityType.COW,3,2,2);
        h.assertTrue(CbcGcImmuneData.infectionMultiplier(mob,trace.strain())==1.0,"mobs have no immune code protection");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void doseAccruesOncePerSecondDecaysAndChecksOnlyAtThresholdWithSharedCooldown(GameTestHelper h) {
        var target=h.spawn(EntityType.COW,2,2,2);var trace=trace("air_transmission:5,contact_transmission:5");long now=System.currentTimeMillis();
        for(int n=0;n<100;n++)CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,0,now,.99);
        near(h,target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString()).getDouble("dose"),10,"duplicates cannot add dose twice in the same second");
        for(int second=1;second<10;second++)h.assertTrue(CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,second*20,now,.99)==CbcGcTransmission.Result.LOW_DOSE,"no chance roll before threshold");
        h.assertTrue(CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,200,now,.99)==CbcGcTransmission.Result.FAILED_CHANCE,"eleventh exposure reaches 100 after decay");
        h.assertTrue(CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.CONTACT,1,true,200,now,0)==CbcGcTransmission.Result.COOLDOWN,"shared strain cooldown prevents route switching");
        near(h,target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString()).getDouble("dose"),100,"failure retains exposure");
        CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,false,240,now,0);
        h.assertTrue(CbcGcInfections.list(target,now).isEmpty(),"accumulation without canRoll cannot infect");
        for(int second=13;second<40;second++)CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,second*20,now,.99);
        h.assertTrue(CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,800,now,0)==CbcGcTransmission.Result.ADDED,"route cooldown expires and a valid roll infects");
        h.assertValueEqual(CbcGcInfections.list(target,now).size(),1,"single strain identity retained");
        h.assertTrue(CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,820,now,0)==CbcGcTransmission.Result.ALREADY_PRESENT,"already infected cannot reset disease age");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void normalRouteLevelsUseApprovedChancesAndCreativeIsImmune(GameTestHelper h) {
        long now=System.currentTimeMillis();
        for(var route:CbcGcTransmission.Route.values()) for(int level=1;level<=5;level++) {
            var trace=trace(route.module+":"+level);var fail=h.spawn(EntityType.COW,2,2,2);var success=h.spawn(EntityType.COW,2,2,2);
            double chance=route==CbcGcTransmission.Route.AIR?new double[]{0,.15,.25,.35,.45,.55}[level]:level*.05;
            h.assertTrue(accumulate(fail,trace,route,chance,now)==CbcGcTransmission.Result.FAILED_CHANCE,"exact upper bound is not a success");
            h.assertTrue(accumulate(success,trace,route,chance-.001,now)==CbcGcTransmission.Result.ADDED,"approved per-level chance");
        }
        var p=player(h);p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        h.assertTrue(CbcGcTransmission.immediate(p,trace("cough:1"),.95,now,0)==CbcGcTransmission.Result.INELIGIBLE,"creative not infected even by injection");
        p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        h.assertFalse(CbcGcTransmission.recipient(p),"spectator never infected");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void airRetriesAtFifteenSecondsWhileOtherRoutesKeepThirty(GameTestHelper h) {
        long now=System.currentTimeMillis();
        for(var route:CbcGcTransmission.Route.values()) {
            var target=h.spawn(EntityType.COW,2,2,2);var trace=trace(route.module+":5");
            h.assertTrue(accumulate(target,trace,route,.99,now)==CbcGcTransmission.Result.FAILED_CHANCE,"first failed attempt at tick200");
            for(int tick=220;tick<=480;tick+=20)
                h.assertTrue(CbcGcTransmission.dose(target,trace,route,1,true,tick,now,0)==CbcGcTransmission.Result.COOLDOWN,"cannot retry before fifteen seconds");
            var result=CbcGcTransmission.dose(target,trace,route,1,true,500,now,0);
            h.assertTrue(result==(route==CbcGcTransmission.Route.AIR?CbcGcTransmission.Result.ADDED:CbcGcTransmission.Result.COOLDOWN),"only air can retry at fifteen seconds");
            if(route!=CbcGcTransmission.Route.AIR) {
                for(int tick=520;tick<800;tick+=20)CbcGcTransmission.dose(target,trace,route,1,true,tick,now,.99);
                h.assertTrue(CbcGcTransmission.dose(target,trace,route,1,true,800,now,0)==CbcGcTransmission.Result.ADDED,"other route still retries at thirty seconds");
            }
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void carrierAndCloudAirRadiiAreFourFourFourFiveSix(GameTestHelper h) {
        long now=System.currentTimeMillis();
        for(int rank=1;rank<=5;rank++) {
            int radius=new int[]{0,4,4,4,5,6}[rank];
            h.assertValueEqual(CbcGcTransmission.airRadius(rank),radius,"approved radius at each air level");
            var source=h.spawn(EntityType.COW,2,2,2);var target=h.spawn(EntityType.COW,2,2,2);var trace=trace("air_transmission:"+rank);carrier(source,trace,now);
            target.setPos(source.getX()+radius+.01,source.getY(),source.getZ());CbcGcTransmissionEvents.process(target,0,now);
            h.assertFalse(target.getPersistentData().getCompound(CbcGcTransmission.KEY).contains(trace.strain().toString()),"carrier cannot expose outside its own rank radius");
            target.setPos(source.getX()+radius,source.getY(),source.getZ());CbcGcTransmissionEvents.process(target,20,now);
            h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).contains(trace.strain().toString()),"carrier reaches exact rank boundary, including5/6 blocks");
            target.getPersistentData().remove(CbcGcTransmission.KEY);
            var data=new CbcGcBioEnvironment();data.release(h.getLevel(),source.getEyePosition(),trace,now);
            target.setPos(source.getX()+radius+.01,source.getY(),source.getZ());data.exposeAir(h.getLevel(),target,40,now);
            h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"cloud also excludes outside its rank radius");
            target.setPos(source.getX()+radius,source.getY(),source.getZ());data.exposeAir(h.getLevel(),target,60,now);
            h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).contains(trace.strain().toString()),"cloud reaches exact rank boundary");
            source.discard();target.discard();
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void airRespectsWallsWhileContactNeedsActualHitboxIntersection(GameTestHelper h) {
        long now=System.currentTimeMillis();var source=h.spawn(EntityType.COW,1,2,2);var target=h.spawn(EntityType.COW,3,2,2);
        carrier(source,trace("air_transmission:5"),now);
        for(int y=1;y<=5;y++)for(int z=0;z<=4;z++)h.setBlock(new net.minecraft.core.BlockPos(2,y,z),net.minecraft.world.level.block.Blocks.STONE);
        h.assertFalse(CbcGcBioEnvironment.visible(h.getLevel(),source.getEyePosition(),target.getEyePosition(),target),"real wall blocks biological air");
        CbcGcTransmissionEvents.process(target,0,now);
        h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"wall prevents exposure, not just the final roll");
        for(int y=1;y<=5;y++)for(int z=0;z<=4;z++)h.setBlock(new net.minecraft.core.BlockPos(2,y,z),net.minecraft.world.level.block.Blocks.AIR);
        CbcGcTransmissionEvents.process(target,20,now);
        h.assertFalse(target.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"air reaches target after wall removal");
        target.getPersistentData().remove(CbcGcTransmission.KEY);carrier(source,trace("contact_transmission:5"),now);
        CbcGcTransmissionEvents.process(target,40,now);h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"contact is not proximity");
        target.setPos(source.getX()+.3,source.getY(),source.getZ());CbcGcTransmissionEvents.process(target,60,now);
        h.assertFalse(target.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"hitbox intersection creates contact exposure");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void waterFillsOnlyConnectedLoadedCellsHasLevelLifetimeAndSurvivesSavedData(GameTestHelper h) {
        long now=System.currentTimeMillis();var data=new CbcGcBioEnvironment();
        for(int x=0;x<8;x++)for(int y=1;y<=5;y++)for(int z=0;z<8;z++)h.setBlock(new net.minecraft.core.BlockPos(x,y,z),net.minecraft.world.level.block.Blocks.WATER);
        var origin=h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        h.assertValueEqual(data.seedWater(h.getLevel(),origin,trace("water_transmission:3"),now),256,"one focus never exceeds 256 connected water cells");
        var traces=data.waterAt(h.getLevel(),origin,now);h.assertValueEqual(traces.size(),1,"water actually contaminated");
        h.assertTrue(traces.getFirst().expiresAt()==now+3*3_600_000L,"level III lasts three real hours");
        var saved=data.save(new CompoundTag(),h.getLevel().registryAccess());var restored=CbcGcBioEnvironment.load(saved,h.getLevel().registryAccess());
        h.assertTrue(restored.waterAt(h.getLevel(),origin,now).equals(traces),"real SavedData roundtrip preserves strain/config/deadline");
        h.assertTrue(restored.waterAt(h.getLevel(),origin,now+3*3_600_000L+1).isEmpty(),"offline real-time expiration pruned");
        h.assertValueEqual(data.seedWater(h.getLevel(),new net.minecraft.core.BlockPos(20000000,60,20000000),trace("water_transmission:5"),now),0,"unloaded water is never fetched or force-loaded");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void pathogenTubeShattersOnceAndCreatesOnlyItsInstalledRoutes(GameTestHelper h) {
        var trace=trace("air_transmission:3");var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.STRAIN_ID,trace.strain().toString());tube.set(CbcGcModDataComponents.PATHOGEN_CONFIG,trace.config());
        var item=h.spawn(EntityType.ITEM,2,2,2);item.setItem(tube);item.setOnGround(true);
        var data=CbcGcBioEnvironment.get(h.getLevel());int before=data.cloudCount();
        h.assertTrue(CbcGcTestTubeSpills.shatterOnLanding(h.getLevel(),item),"real assembled pathogen tube shatters");
        h.assertValueEqual(data.cloudCount(),before+1,"one biological air cloud created");
        h.assertFalse(CbcGcTestTubeSpills.shatterOnLanding(h.getLevel(),item),"removed item cannot emit twice");
        var none=trace("cough:1");data.release(h.getLevel(),item.position(),none,System.currentTimeMillis());
        h.assertValueEqual(data.cloudCount(),before+1,"a symptom alone never creates an air route");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void equipmentProtectionSeparatesBiofiltersChemicalFiltersAndMedicalMasks(GameTestHelper h) {
        var p=player(h);var maskItem=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("createbigcannons:gas_mask"));
        var mask=new ItemStack(maskItem);p.setItemSlot(EquipmentSlot.HEAD,mask);
        mask.set(CbcGcModDataComponents.INSTALLED_FILTER,new net.mcreator.cbcgc.gasmask.CbcGcInstalledFilter(new ItemStack(CbcGcModItems.FILTER_UNIVERSAL.get())));
        near(h,CbcGcBioProtection.multiplier(p,CbcGcTransmission.Route.AIR),1,"chemical universal cartridge does not filter pathogens");
        mask.set(CbcGcModDataComponents.INSTALLED_FILTER,new net.mcreator.cbcgc.gasmask.CbcGcInstalledFilter(new ItemStack(CbcGcModItems.FILTER_BIOLOGICAL.get())));
        near(h,CbcGcBioProtection.multiplier(p,CbcGcTransmission.Route.AIR),0,"biofilter blocks exposure before it accumulates");
        var trace=trace("air_transmission:5");
        h.assertTrue(CbcGcTransmission.dose(p,trace,CbcGcTransmission.Route.AIR,1,true,0,System.currentTimeMillis(),0)==CbcGcTransmission.Result.PROTECTED,"filter prevents exposure");
        h.assertTrue(p.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"sealed exposure is not stored");
        var medical=new ItemStack(CbcGcModItems.MEDICAL_MASK.get());p.setItemSlot(EquipmentSlot.HEAD,medical);
        near(h,CbcGcBioProtection.multiplier(p,CbcGcTransmission.Route.AIR),.5,"medical mask halves chance");
        var tick=new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(p);
        for(int i=0;i<3599;i++)CbcGcBioProtection.tick(tick);
        h.assertFalse(medical.isEmpty(),"mask lasts until the full 3600th worn tick");CbcGcBioProtection.tick(tick);
        h.assertTrue(medical.isEmpty(),"medical mask expires after three minutes of continuous wear");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void itemContaminationInheritsSplitsMergesEarliestAndNeverContaminatesFoodOrFluids(GameTestHelper h) {
        long now=System.currentTimeMillis();var source=h.spawn(EntityType.COW,2,2,2);var trace=trace("object_transmission:5,drying_resistance:5");carrier(source,trace,now);
        var stack=new ItemStack(Items.PAPER,20);CbcGcItemContamination.contaminate(source,stack,now);
        h.assertValueEqual(CbcGcItemContamination.traces(stack,now).size(),1,"porous paper contaminated from real infected source");
        near(h,CbcGcItemContamination.lifetime(trace.blueprint())/3_600_000.0,168,"drying resistance respects 168h cap");
        var half=stack.split(7);h.assertTrue(CbcGcItemContamination.traces(stack,now).equals(CbcGcItemContamination.traces(half,now)),"split copies contamination without per-unit objects");
        var early=new CbcGcBioTrace(trace.strain(),trace.config(),now+1000);half.set(CbcGcModDataComponents.BIO_TRACES,java.util.List.of(early));
        h.assertTrue(CbcGcItemContamination.mergeStacks(stack,half,64,now),"same strain combines physically");
        h.assertValueEqual(stack.getCount(),20,"no item count change after split/recombine");
        h.assertTrue(CbcGcItemContamination.traces(stack,now).getFirst().expiresAt()==now+1000,"earliest expiration retained");
        var different=new ItemStack(Items.PAPER,3);different.set(CbcGcModDataComponents.BIO_TRACES,java.util.List.of(trace("object_transmission:1")));
        h.assertFalse(CbcGcItemContamination.mergeStacks(stack,different,64,now),"different strain cannot combine");
        h.assertTrue(CbcGcItemContamination.traces(stack,now+1001).isEmpty(),"expired items cease transmitting");
        for(var item:java.util.List.of(Items.BREAD,Items.WATER_BUCKET,CbcGcModItems.TEST_TUBE.get(),CbcGcModItems.SYRINGE.get()))
            h.assertFalse(CbcGcItemContamination.eligible(new ItemStack(item)),"food/fluid containers/syringes excluded from object route");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void directInjectionHasNinetyFivePercentWithoutBloodModuleAndConsumesOneRealContent(GameTestHelper h) {
        long now=System.currentTimeMillis();var trace=trace("cough:1");
        var fail=h.spawn(EntityType.COW,3,2,2);var success=h.spawn(EntityType.COW,3,2,2);
        h.assertTrue(CbcGcTransmission.immediate(fail,trace,.95,now,.95)==CbcGcTransmission.Result.FAILED_CHANCE,"95 percent is a strict chance boundary");
        h.assertTrue(CbcGcTransmission.immediate(success,trace,.95,now,.949)==CbcGcTransmission.Result.ADDED,"no blood module required");
        var p=player(h);var target=h.spawn(EntityType.COW,3,2,2);target.getRandom().setSeed(0);
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());syringe.set(CbcGcModDataComponents.SYRINGE_CONTENTS,java.util.List.of(trace));
        syringe.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE,1);p.setItemInHand(InteractionHand.MAIN_HAND,syringe);
        h.assertTrue(CbcGcSyringePathogens.inject(p,target,InteractionHand.MAIN_HAND).consumesAction(),"real injection uses item/reach/protection path");
        h.assertTrue(CbcGcTransmission.has(target,trace.strain(),now),"seeded roll injects the real pathogen");
        h.assertFalse(CbcGcSyringePathogens.filled(syringe),"contents consumed and actual syringe remains empty");h.assertValueEqual(syringe.getCount(),1,"no duplicate syringe");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void needleIsIndependentOfBloodAndAntisepticActuallySterilizesOnlyEmptyNeedles(GameTestHelper h) {
        long now=System.currentTimeMillis();var infected=player(h);carrier(infected,trace("blood_transmission:5"),now);
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());var collector=player(h);
        CbcGcSyringePathogens.draw(collector,infected,syringe,now);
        h.assertValueEqual(CbcGcSyringePathogens.needle(syringe).size(),1,"sampling infected donor contaminates outside needle");
        CbcGcSyringePathogens.empty(syringe);
        h.assertFalse(CbcGcSyringePathogens.needle(syringe).isEmpty(),"removing blood is not sterilization");h.assertValueEqual(syringe.getMaxStackSize(),1,"dirty empty syringes cannot stack into clean ones");
        var target=player(h);target.getRandom().setSeed(0);CbcGcSyringePathogens.draw(collector,target,syringe,now);
        h.assertFalse(CbcGcInfections.list(target,now).isEmpty(),"dirty level V needle can infect a new sampled player");
        CbcGcSyringePathogens.empty(syringe);collector.setItemInHand(InteractionHand.OFF_HAND,syringe);
        collector.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.EQUIPMENT_ANTISEPTIC.get()));
        ((CbcGcEquipmentAntisepticItem)CbcGcModItems.EQUIPMENT_ANTISEPTIC.get()).use(h.getLevel(),collector,InteractionHand.MAIN_HAND);
        h.assertTrue(CbcGcSyringePathogens.needle(syringe).isEmpty(),"equipment antiseptic removes outside contamination");
        h.assertValueEqual(syringe.getMaxStackSize(),1,"treated syringe has the same one-item limit regardless of contamination");
        h.assertTrue(collector.getMainHandItem().is(Items.GLASS_BOTTLE),"one antiseptic consumed, bottle returned");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void bloodChancesArePerLevelAndShieldedOrProjectileDamageNeverSplashes(GameTestHelper h) {
        long now=System.currentTimeMillis();
        for(int rank=1;rank<=5;rank++) {
            var source=h.spawn(EntityType.COW,2,2,2);carrier(source,trace("blood_transmission:"+rank+",bleeding:1"),now);
            var fail=h.spawn(EntityType.COW,2,2,2);var pass=h.spawn(EntityType.COW,2,2,2);
            CbcGcBloodTransmission.splash(source,fail,false,now,rank*.08);h.assertTrue(CbcGcInfections.list(fail,now).isEmpty(),"blood chance upper bound");
            CbcGcBloodTransmission.splash(source,pass,false,now,rank*.08-.001);h.assertFalse(CbcGcInfections.list(pass,now).isEmpty(),"blood chance 8/16/24/32/40 percent");
        }
        var victim=h.spawn(EntityType.COW,2,2,2);carrier(victim,trace("blood_transmission:5"),now);var attacker=h.spawn(EntityType.ZOMBIE,2,2,3);
        var container=new net.neoforged.neoforge.common.damagesource.DamageContainer(victim.damageSources().mobAttack(attacker),10);
        var shield=new net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent(victim,container,true);shield.setBlockedDamage(5);container.setBlockedDamage(shield);
        for(int i=0;i<100;i++)CbcGcBloodTransmission.damage(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(victim,container));
        h.assertTrue(CbcGcInfections.list(attacker,now).isEmpty(),"even partially shield-blocked hits produce no infectious splash");
        var unblocked=new net.neoforged.neoforge.common.damagesource.DamageContainer(victim.damageSources().mobAttack(attacker),1);
        for(int i=0;i<100 && CbcGcInfections.list(attacker,now).isEmpty();i++)CbcGcBloodTransmission.damage(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(victim,unblocked));
        h.assertFalse(CbcGcInfections.list(attacker,now).isEmpty(),"unblocked melee can infect an attacking mob");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void armorAttemptsAreSpacedByAFullMinuteRatherThanGlobalMinuteBoundaries(GameTestHelper h) {
        long now=System.currentTimeMillis();var target=h.spawn(EntityType.COW,2,2,2);var trace=trace("object_transmission:1");
        var armor=new ItemStack(Items.LEATHER_HELMET);armor.set(CbcGcModDataComponents.BIO_TRACES,java.util.List.of(trace));
        for(int tick=980;tick<1180;tick+=20)CbcGcItemContamination.expose(target,armor,false,tick,now);
        target.getRandom().setSeed(0);CbcGcItemContamination.exposeArmor(target,armor,1180,now);
        var state=target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString());
        h.assertTrue(state.getLong("route_OBJECT")==1180,"armor rolls when exposure is ready");
        for(int tick=1200;tick<2380;tick+=20)CbcGcItemContamination.exposeArmor(target,armor,tick,now);
        h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString()).getLong("route_OBJECT")==1180,"minute boundary and normal 30s cooldown do not permit early armor attempts");
        CbcGcItemContamination.exposeArmor(target,armor,2380,now);
        h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString()).getLong("route_OBJECT")==2380,"next armor roll after a full minute");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void tubeFillingPreservesNeedleAndNeverDuplicatesSyringes(GameTestHelper h) {
        var p=player(h);var trace=trace("cough:1");var dirty=trace("blood_transmission:1");
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());syringe.set(CbcGcModDataComponents.DIRTY_NEEDLE,java.util.List.of(dirty));
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());tube.set(CbcGcModDataComponents.STRAIN_ID,trace.strain().toString());tube.set(CbcGcModDataComponents.PATHOGEN_CONFIG,trace.config());
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe);p.setItemInHand(InteractionHand.OFF_HAND,tube);
        h.assertTrue(CbcGcSyringePathogens.fillFromTube(p,InteractionHand.MAIN_HAND),"fill with actual pathogen tube");
        h.assertTrue(CbcGcSyringePathogens.contents(p.getMainHandItem()).equals(java.util.List.of(trace)),"pathogen transferred independently of blood module");
        h.assertTrue(CbcGcSyringePathogens.needle(p.getMainHandItem()).equals(java.util.List.of(dirty)),"filling cannot sterilize outside needle");
        h.assertValueEqual(p.getMainHandItem().getCount(),1,"one syringe remains");
        h.assertFalse(tube.has(CbcGcModDataComponents.STRAIN_ID),"tube consumed its pathogen, not the glass");
        h.assertFalse(CbcGcSyringePathogens.fillFromTube(p,InteractionHand.MAIN_HAND),"cannot refill full syringe");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void dirtyNeedleAllFiveChancesMatchActualSamplingRolls(GameTestHelper h) {
        long now=System.currentTimeMillis();var collector=player(h);
        for(int rank=1;rank<=5;rank++)for(int seed=0;seed<20;seed++) {
            var donor=h.spawn(EntityType.COW,2,2,2);donor.getRandom().setSeed(seed);double roll=donor.getRandom().nextDouble();donor.getRandom().setSeed(seed);
            var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());var trace=trace("blood_transmission:"+rank);
            syringe.set(CbcGcModDataComponents.DIRTY_NEEDLE,java.util.List.of(trace));
            CbcGcSyringePathogens.draw(collector,donor,syringe,now);
            h.assertTrue(CbcGcTransmission.has(donor,trace.strain(),now)==(roll<.4+.1*rank),"needle level "+rank+" agrees with 50/60/70/80/90 percent chance");
            h.assertTrue(CbcGcSyringePathogens.contents(syringe).isEmpty(),"new infection cannot retroactively enter drawn blood");donor.discard();
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allWaterLifetimesAndSuitObjectProtection(GameTestHelper h) {
        for(String id:java.util.List.of("medical_mask_craft","filter_biological_craft","equipment_antiseptic_craft"))
            h.assertTrue(h.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_gc",id)).isPresent(),"PPE recipe actually loaded: "+id);
        long now=System.currentTimeMillis();var origin=h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));h.setBlock(new net.minecraft.core.BlockPos(2,2,2),net.minecraft.world.level.block.Blocks.WATER);
        for(int rank=1;rank<=5;rank++) {
            var data=new CbcGcBioEnvironment();data.seedWater(h.getLevel(),origin,trace("water_transmission:"+rank),now);
            h.assertTrue(data.waterAt(h.getLevel(),origin,now).getFirst().expiresAt()==now+rank*3_600_000L,"real-hour water duration at each rank");
        }
        var p=player(h);
        p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(CbcGcModItems.SEVA_HELMET.get()));
        p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(CbcGcModItems.SEVA_SUIT.get()));
        p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(CbcGcModItems.SEVA_LEGGINGS.get()));
        p.setItemSlot(EquipmentSlot.FEET,new ItemStack(CbcGcModItems.SEVA_BOOTS.get()));
        near(h,CbcGcBioProtection.multiplier(p,CbcGcTransmission.Route.OBJECT),0,"full SEVA blocks objects without air supply");
        near(h,CbcGcBioProtection.multiplier(p,CbcGcTransmission.Route.AIR),1,"SEVA without air supply does not invent respiratory protection");
        near(h,CbcGcBioProtection.multiplier(p,CbcGcTransmission.Route.WATER),1,"no unagreed water protection");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void actualBleedingDamageExposesOnlyPlayersStrictlyWithinThreeBlocks(GameTestHelper h) {
        long now=System.currentTimeMillis();var source=h.spawn(EntityType.COW,2,2,2);source.setNoAi(true);
        var trace=trace("blood_transmission:5,bleeding:1");carrier(source,trace,now);
        var near=player(h);near.setPos(source.getX()+2,source.getY(),source.getZ());h.getLevel().addFreshEntity(near);
        var boundary=player(h);boundary.setPos(source.getX()+3,source.getY(),source.getZ());h.getLevel().addFreshEntity(boundary);
        var mob=h.spawn(EntityType.COW,2,2,3);
        try {
            for(int n=0;n<100 && !CbcGcTransmission.has(near,trace.strain(),now);n++) {
                source.invulnerableTime=0;source.hurt(net.mcreator.cbcgc.damage.CbcGcDamageTypes.bleeding(h.getLevel()),.01F);
            }
            h.assertTrue(CbcGcTransmission.has(near,trace.strain(),now),"actual hurt() bleeding dispatches the registered transmission event");
            h.assertFalse(CbcGcTransmission.has(boundary,trace.strain(),now),"exactly three blocks is not closer than three");
            h.assertFalse(CbcGcTransmission.has(mob,trace.strain(),now),"bleeding splash recipients are other players, not nearby livestock");
        } finally {near.discard();boundary.discard();}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void projectileAndThornsNeverCountAsMeleeSplashes(GameTestHelper h) {
        long now=System.currentTimeMillis();var source=h.spawn(EntityType.COW,2,2,2);carrier(source,trace("blood_transmission:5"),now);
        var attacker=h.spawn(EntityType.ZOMBIE,2,2,3);var arrow=h.spawn(EntityType.ARROW,2,2,3);
        for(var damage:java.util.List.of(source.damageSources().arrow(arrow,attacker),source.damageSources().thorns(attacker))) {
            var container=new net.neoforged.neoforge.common.damagesource.DamageContainer(damage,1);
            for(int n=0;n<100;n++)CbcGcBloodTransmission.damage(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(source,container));
        }
        h.assertTrue(CbcGcInfections.list(attacker,now).isEmpty(),"neither projectile nor thorns is a bloody melee hit");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void serverRecipientSwitchBlocksPlayersButNotMobs(GameTestHelper h) throws Exception {
        var field=net.mcreator.cbcgc.config.CbcGcBioConfig.class.getDeclaredField("TRANSMIT_PLAYERS");field.setAccessible(true);
        var setting=(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)field.get(null);boolean original=setting.get();
        long now=System.currentTimeMillis();var p=player(h);var trace=trace("cough:1");var mob=h.spawn(EntityType.COW,2,2,2);
        try {
            setting.set(false);
            h.assertTrue(CbcGcTransmission.immediate(p,trace,.95,now,0)==CbcGcTransmission.Result.INELIGIBLE,"server switch blocks injections too");
            h.assertTrue(CbcGcTransmission.dose(p,trace("air_transmission:5"),CbcGcTransmission.Route.AIR,1,true,0,now,0)==CbcGcTransmission.Result.INELIGIBLE,"server switch blocks ambient player dose");
            h.assertTrue(CbcGcTransmission.immediate(mob,trace,.95,now,0)==CbcGcTransmission.Result.ADDED,"mob recipients remain enabled");
            setting.set(true);h.assertTrue(CbcGcTransmission.immediate(p,trace,.95,now,0)==CbcGcTransmission.Result.ADDED,"re-enabling permits infection without consent dialog");
        } finally {setting.set(original);}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void canceledRealMeleeDamageNeverDispatchesBloodSplash(GameTestHelper h) {
        long now=System.currentTimeMillis();var source=h.spawn(EntityType.COW,2,2,2);carrier(source,trace("blood_transmission:5"),now);
        var attacker=h.spawn(EntityType.ZOMBIE,2,2,3);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> cancel=e->{if(e.getEntity()==source)e.setCanceled(true);};
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(cancel);
        try {
            for(int n=0;n<100;n++){source.invulnerableTime=0;source.hurt(source.damageSources().mobAttack(attacker),1);}
            h.assertTrue(CbcGcInfections.list(attacker,now).isEmpty(),"protection cancellation prevents actual blood transmission event");
        } finally {net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(cancel);}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void tracesRoundtripComponentsAndExposureHasABoundedPersistentMap(GameTestHelper h) {
        long now=System.currentTimeMillis();var p=player(h);var stack=new ItemStack(CbcGcModItems.SYRINGE.get());var traces=java.util.List.of(trace("blood_transmission:3"));
        stack.set(CbcGcModDataComponents.DIRTY_NEEDLE,traces);stack.set(CbcGcModDataComponents.SYRINGE_CONTENTS,traces);
        var encoded=stack.save(h.getLevel().registryAccess());var loaded=ItemStack.parseOptional(h.getLevel().registryAccess(),(CompoundTag)encoded);
        h.assertTrue(CbcGcSyringePathogens.needle(loaded).equals(traces) && CbcGcSyringePathogens.contents(loaded).equals(traces),"dirty needle and contents independently survive real ItemStack save/load");
        for(int n=0;n<8;n++)CbcGcTransmission.dose(p,trace("air_transmission:1"),CbcGcTransmission.Route.AIR,1,true,0,now,.99);
        h.assertTrue(CbcGcTransmission.dose(p,trace("air_transmission:1"),CbcGcTransmission.Route.AIR,1,true,0,now,.99)==CbcGcTransmission.Result.FULL,"ninth exposure does not grow the map");
        var copy=player(h);CbcGcTransmission.clone(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(copy,p,true));
        h.assertTrue(copy.getPersistentData().getCompound(CbcGcTransmission.KEY).equals(p.getPersistentData().getCompound(CbcGcTransmission.KEY)),"clone preserves exposure, no relog/death reset exploit");
        h.succeed();
    }
}
