package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcReferenceStationBlockEntity;
import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.menu.CbcGcReferenceStationMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcReferenceStationGameTests {
    private static ItemStack blood(GameTestHelper h,UUID... strains) {
        var donor=UUID.randomUUID();var snapshot=CbcGcImmuneData.get(h.getLevel()).capture(donor,List.of(strains));
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.parse("minecraft:player"),
                donor,"Reference donor",0xAA0000,1,Optional.of(snapshot)));return tube;
    }
    private record Fixture(CbcGcReferenceStationBlockEntity machine,ServerPlayer player,CbcGcReferenceStationMenu menu){}
    private static Fixture fixture(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.REFERENCE_STATION.get().defaultBlockState());
        var be=(CbcGcReferenceStationBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"reference-station"));
        player.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        var menu=new CbcGcReferenceStationMenu(1,player.getInventory(),be);player.containerMenu=menu;
        be.setItem(1,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),3));
        be.setItem(2,new ItemStack(CbcGcModItems.TEST_TUBE.get()));return new Fixture(be,player,menu);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void stationRequiresCleanEmptyTubeAndAcceptsNucleotideKitsOnly(GameTestHelper h) {
        int vessel=CbcGcReferenceStationBlockEntity.VESSEL,kit=CbcGcReferenceStationBlockEntity.KIT;
        var empty=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        h.assertTrue(CbcGcReferenceStationBlockEntity.accepts(vessel,empty),"clean empty tube accepted");
        h.assertFalse(CbcGcReferenceStationBlockEntity.accepts(vessel,new ItemStack(Items.GLASS_BOTTLE)),"old bottle no longer accepted");
        h.assertFalse(CbcGcReferenceStationBlockEntity.accepts(vessel,blood(h)),"blood tube not spent as empty vessel");
        var wet=empty.copy();CbcGcTestTubeItem.handler(wet).fill(new net.neoforged.neoforge.fluids.FluidStack(
                net.minecraft.world.level.material.Fluids.WATER,250),net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        h.assertFalse(CbcGcReferenceStationBlockEntity.accepts(vessel,wet),"filled tube rejected");
        var dirty=empty.copy();dirty.set(CbcGcModDataComponents.TUBE_RESIDUE,List.of(new CbcGcBioTrace(UUID.randomUUID(),
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=blood_transmission:1",Long.MAX_VALUE)));
        h.assertFalse(CbcGcReferenceStationBlockEntity.accepts(vessel,dirty),"dirty tube rejected");
        h.assertTrue(CbcGcReferenceStationBlockEntity.accepts(kit,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get())),"named basic kit accepted");
        h.assertFalse(CbcGcReferenceStationBlockEntity.accepts(kit,new ItemStack(Items.PAPER)),"wrong ingredient rejected");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void missingEmptyTubeDoesNotSpendResourcesAndRearIsTheOnlyDriveFace(GameTestHelper h) {
        var f=fixture(h);f.machine.setItem(0,blood(h,UUID.randomUUID()));f.machine.removeItem(2,64);
        h.assertFalse(f.machine.activate(f.player),"missing empty tube prevents work");
        h.assertValueEqual(f.machine.getItem(1).getCount(),3,"missing empty tube never spends kit");
        h.assertFalse(f.machine.working(),"no hidden pending work");
        var block=(net.mcreator.cbcgc.block.CbcGcReferenceStationBlock)CbcGcModBlocks.REFERENCE_STATION.get();
        for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var state=block.defaultBlockState().setValue(net.mcreator.cbcgc.block.CbcGcReferenceStationBlock.FACING,facing);
            for(var side:net.minecraft.core.Direction.values())
                h.assertTrue(block.hasShaftTowards(h.getLevel(),f.machine.getBlockPos(),state,side)==(side==facing.getOpposite()),
                        "only rear face accepts shaft in every orientation");
        }
        h.assertValueEqual(f.machine.data.get(3),0,"stopped drive visible");
        f.machine.setSpeed(32);h.assertValueEqual(f.machine.data.get(3),3200,"connected drive speed visible");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fractionalShaftWorkSurvivesReloadReversalAndOverload(GameTestHelper h) {
        var f=fixture(h);var machine=f.machine;
        machine.setItem(0,blood(h));
        h.assertTrue(machine.activate(f.player),"one paid batch");
        machine.setSpeed(32);
        for(int i=0;i<7;i++)machine.serverTick();
        h.assertValueEqual(f.menu.data(0),0,"seven eighths must not round up");
        var lookup=h.getLevel().registryAccess();
        var saved=machine.saveWithoutMetadata(lookup);
        machine.setSpeed(256);machine.serverTick();
        machine.loadWithComponents(saved,lookup);
        machine.setSpeed(-32);
        machine.updateFromNetwork(64,128,2);
        for(int i=0;i<32;i++)machine.serverTick();
        h.assertTrue(f.menu.data(3)<0 && f.menu.data(0)==0,"overload stops the drive");
        machine.updateFromNetwork(512,128,2);machine.serverTick();
        h.assertValueEqual(f.menu.data(0),1,"last eighth completes after reload with opposite rotation");
        machine.setSpeed(128);
        for(int i=0;i<2397;i++)machine.serverTick();
        h.assertTrue(machine.working() && machine.getItem(3).isEmpty(),"half tick left at 128 RPM");
        machine.serverTick();
        h.assertTrue(!machine.working() && machine.getItem(3).is(CbcGcModItems.SAFE_REFERENCE),"completion on exact boundary");
        h.assertValueEqual(machine.getItem(1).getCount(),2,"changes of drive never charge again");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void stationPaysOncePausesWithoutRotationAndRestoresWork(GameTestHelper h) {
        var f=fixture(h);var tube=blood(h,UUID.randomUUID());f.machine.setItem(0,tube);
        h.assertTrue(f.menu.clickMenuButton(f.player,0),"work starts through server menu");
        h.assertValueEqual(f.machine.getItem(1).getCount(),2,"one kit paid");
        h.assertTrue(f.machine.getItem(2).isEmpty(),"one empty tube paid");
        h.assertFalse(f.menu.clickMenuButton(f.player,0),"cannot double start");
        h.assertTrue(f.machine.removeItem(0,1).isEmpty(),"sample locked");
        h.assertFalse(f.menu.slots.get(0).mayPickup(f.player),"menu cannot extract during work");
        f.machine.setSpeed(0);f.machine.serverTick();
        h.assertValueEqual(f.machine.data.get(0),0,"rotation is required");
        f.machine.setSpeed(256);f.machine.serverTick();
        var saved=f.machine.saveWithoutMetadata(h.getLevel().registryAccess());
        f.machine.loadWithComponents(saved,h.getLevel().registryAccess());f.machine.setSpeed(256);
        h.assertTrue(f.machine.working(),"pending work persists");
        h.assertValueEqual(f.machine.data.get(0),1,"only online progress persisted");
        for(int i=1;i<CbcGcReferenceStationBlockEntity.WORK_TICKS;i++)f.machine.serverTick();
        h.assertFalse(f.machine.working(),"work completes in 60 seconds at 256 RPM");
        h.assertTrue(f.machine.getItem(3).is(CbcGcModItems.SAFE_REFERENCE),"inert reference produced");
        h.assertTrue(ItemStack.isSameItemSameComponents(f.machine.getItem(0),tube),"original sample preserved");
        h.assertFalse(f.menu.clickMenuButton(f.player,0),"occupied output prevents payment");
        h.assertValueEqual(f.machine.getItem(1).getCount(),2,"no repeated payment at completion");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void mixedBloodYieldsOneHiddenStableTargetWithoutEnumeration(GameTestHelper h) {
        var a=UUID.randomUUID();var b=UUID.randomUUID();var tube=blood(h,a,b);
        var store=CbcGcSafeReferences.get(h.getLevel());
        var material=store.prepare(h.getLevel(),tube);
        var token=CbcGcSafeReferences.token(material).orElseThrow();
        var chosen=store.target(token).orElseThrow();
        h.assertTrue(chosen.equals(a) || chosen.equals(b),"exactly one existing target selected");
        for(int i=0;i<5;i++)h.assertTrue(ItemStack.isSameItemSameComponents(material,store.prepare(h.getLevel(),tube)),
                "repeating same specimen cannot enumerate other pathogens");
        var publicData=material.get(DataComponents.CUSTOM_DATA).copyTag().getCompound(CbcGcSafeReferences.KEY);
        h.assertTrue(publicData.getAllKeys().equals(Set.of("Token")),"only opaque identifier public");
        h.assertFalse(token.equals(a) || token.equals(b),"token is not a pathogen UUID");
        var other=chosen.equals(a)?b:a;
        h.assertTrue(CbcGcRapidTests.detect(h.getLevel(),blood(h,chosen),token).orElseThrow(),"chosen target detected");
        h.assertFalse(CbcGcRapidTests.detect(h.getLevel(),blood(h,other),token).orElseThrow(),"other disease not detected");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inertReferenceIsNotInjectableCultivableOrInfectious(GameTestHelper h) {
        var material=CbcGcSafeReferences.get(h.getLevel()).prepare(h.getLevel(),blood(h,UUID.randomUUID()));
        h.assertFalse(CbcGcTubePathogens.sample(material),"no sample components");
        h.assertTrue(CbcGcTubePathogens.contents(material).isEmpty(),"no viable trace");
        h.assertTrue(CbcGcSyringeItem.sample(material)==null,"no injectable blood");
        h.assertTrue(CbcGcTestTubeItem.fluid(material).isEmpty(),"no transferable fluid");
        h.assertFalse(material.has(CbcGcModDataComponents.STRAIN_ID) || material.has(CbcGcModDataComponents.PATHOGEN_CONFIG),"not live culture");
        h.assertTrue(material.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM)==null,"no item fluid capability");
        var f=fixture(h);
        f.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        f.player.setItemInHand(InteractionHand.OFF_HAND,material);
        h.assertFalse(CbcGcSyringePathogens.fillFromTube(f.player,InteractionHand.MAIN_HAND),"real syringe transfer refuses inert reference");
        h.assertTrue(CbcGcSyringeItem.sample(f.player.getMainHandItem())==null,"syringe stays empty");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breakingWorkingStationDropsInputButNotUnfinishedReference(GameTestHelper h) {
        var f=fixture(h);f.machine.setItem(0,blood(h,UUID.randomUUID()));
        h.assertTrue(f.machine.activate(f.player),"paid work started");
        var pos=f.machine.getBlockPos();
        h.getLevel().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        var dropped=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1));
        h.assertTrue(dropped.stream().anyMatch(e->e.getItem().is(CbcGcModItems.TEST_TUBE)),"input blood tube returned on block removal");
        h.assertFalse(dropped.stream().anyMatch(e->e.getItem().is(CbcGcModItems.SAFE_REFERENCE)),"unfinished reference cannot be claimed by breaking");
        h.assertValueEqual(dropped.stream().filter(e->e.getItem().is(CbcGcModItems.BASIC_NUCLEOTIDE_KIT))
                .mapToInt(e->e.getItem().getCount()).sum(),2,"only unspent kits dropped");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void invalidReferenceCannotSetTargetAndOldConfiguredTestsAreNotFalseNegatives(GameTestHelper h) {
        var f=fixture(h);var p=f.player;
        var material=new ItemStack(CbcGcModItems.SAFE_REFERENCE.get());
        var tag=new CompoundTag();tag.putUUID("Token",UUID.randomUUID());
        CustomData.update(DataComponents.CUSTOM_DATA,material,root->root.put(CbcGcSafeReferences.KEY,tag));
        var kit=new ItemStack(CbcGcModItems.RAPID_TEST.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,kit);p.setItemInHand(InteractionHand.OFF_HAND,material);p.setShiftKeyDown(true);
        kit.getItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);
        h.assertFalse(CbcGcRapidTestItem.data(kit).hasUUID("Target"),"forged token rejected");
        h.assertTrue(CbcGcRapidTests.detect(h.getLevel(),blood(h),UUID.randomUUID()).isEmpty(),"legacy or foreign target is invalid, not negative");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void emptyBloodDoesNotBecomeAUniversalNegativeAssayOrExposeCount(GameTestHelper h) {
        var f=fixture(h);f.machine.setItem(0,blood(h));
        h.assertTrue(f.machine.activate(f.player),"valid sample without target uses identical work path");
        h.assertValueEqual(f.machine.data.getCount(),4,"only progress, duration, working and drive state");
        h.assertValueEqual(f.machine.data.get(1),1200,"same duration");
        h.assertValueEqual(f.machine.getItem(1).getCount(),2,"same cost");
        f.machine.setSpeed(256);for(int i=0;i<1200;i++)f.machine.serverTick();
        var material=f.machine.getItem(3);
        h.assertTrue(material.is(CbcGcModItems.SAFE_REFERENCE),"same output item");
        var token=CbcGcSafeReferences.token(material).orElseThrow();
        h.assertTrue(CbcGcRapidTests.detect(h.getLevel(),blood(h,UUID.randomUUID()),token).isEmpty(),"no target is inconclusive, never universal negative");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void referenceMappingsSurviveReloadWithoutSendingTargetsToItems(GameTestHelper h) {
        var target=UUID.randomUUID();var tube=blood(h,target);var store=CbcGcSafeReferences.get(h.getLevel());
        var material=store.prepare(h.getLevel(),tube);var token=CbcGcSafeReferences.token(material).orElseThrow();
        var restored=CbcGcSafeReferences.load(store.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(restored.target(token).orElseThrow().equals(target),"hidden target saved");
        h.assertTrue(ItemStack.isSameItemSameComponents(restored.prepare(h.getLevel(),tube),material),"stable public token restored");
        var foreign=new CbcGcSafeReferences();h.assertFalse(foreign.known(token),"foreign world cannot use token");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void stationRejectsUnverifiableBloodWithoutConsumingResources(GameTestHelper h) {
        var f=fixture(h);var tube=blood(h,UUID.randomUUID());var original=CbcGcTubePathogens.blood(tube);
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(original.donorType(),UUID.randomUUID(),
                original.donorName(),original.rgb(),original.collectedAt(),original.snapshotId()));
        f.machine.setItem(0,tube);
        h.assertFalse(f.machine.activate(f.player),"forged donor rejected");
        h.assertValueEqual(f.machine.getItem(1).getCount(),3,"kit retained");
        h.assertValueEqual(f.machine.getItem(2).getCount(),1,"empty tube retained");
        h.assertTrue(CbcGcModBlocks.REFERENCE_STATION.get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),"station mineable");
        h.succeed();
    }
}
