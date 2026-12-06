package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcBloodTubeGameTests {
    private static CbcGcBioTrace trace(String modules){return new CbcGcBioTrace(java.util.UUID.randomUUID(),"chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules="+modules,Long.MAX_VALUE);}
    private static CbcGcBloodSample blood(){return new CbcGcBloodSample(net.minecraft.resources.ResourceLocation.parse("minecraft:cow"),java.util.UUID.randomUUID(),"Donor",0xA03030,42);}
    private static ItemStack syringe(CbcGcBloodSample blood,java.util.List<CbcGcBioTrace> traces) {
        var s=new ItemStack(CbcGcModItems.SYRINGE.get());if(blood!=null)s.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood);
        if(!traces.isEmpty())s.set(CbcGcModDataComponents.SYRINGE_CONTENTS,traces);s.set(DataComponents.MAX_STACK_SIZE,1);return s;
    }
    private static ServerPlayer player(GameTestHelper h) {
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"blood-tubes"));
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);var pos=h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);return p;
    }
    private static void ready(ServerPlayer p){p.getCooldowns().removeCooldown(CbcGcModItems.SYRINGE.get());}
    private static String name(ItemStack stack){return ((net.minecraft.network.chat.contents.TranslatableContents)stack.getItem().getName(stack).getContents()).getKey();}
    @GameTest(template="empty",timeoutTicks=40)
    public static void playerBloodSnapshotSurvivesTransfersAndIsNotRecomputed(GameTestHelper h) {
        var p=player(h);p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        var strain=trace("cough:1");long now=System.currentTimeMillis();
        CbcGcInfections.transmit(p,strain.infection(now),now);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        var syringe=(CbcGcSyringeItem)CbcGcModItems.SYRINGE.get();
        h.assertTrue(syringe.draw(p,p,InteractionHand.MAIN_HAND).consumesAction(),"blood draw succeeds");
        var sample=CbcGcSyringeItem.sample(p.getMainHandItem());
        h.assertTrue(sample!=null && sample.snapshotId().isPresent(),"player sample has opaque server snapshot id");
        var data=CbcGcImmuneData.get(h.getLevel());
        var snapshot=data.snapshot(sample.snapshotId().orElseThrow()).orElseThrow();
        h.assertTrue(snapshot.immuneCode().equals(data.playerCode(p.getUUID())) && snapshot.strains().contains(strain.strain()),
                "snapshot contains donor code and strain even during incubation");
        h.assertTrue("dsdna".equals(snapshot.genomeTypes().get(strain.strain())),"public genome type captured at collection");
        h.assertTrue(snapshot.collectedAtMillis()>0,"real collection time captured on server");
        CbcGcInfections.clear(p,null,now);
        ready(p);h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"sample moved to tube");
        h.assertTrue(CbcGcTubePathogens.blood(p.getOffhandItem()).equals(sample),"tube preserves opaque id");
        ready(p);h.assertTrue(CbcGcSyringePathogens.fillFromTube(p,InteractionHand.MAIN_HAND),"sample returned to syringe");
        h.assertTrue(data.snapshot(CbcGcSyringeItem.sample(p.getMainHandItem()).snapshotId().orElseThrow()).orElseThrow().equals(snapshot),
                "snapshot remains unchanged after donor state changes and transfers");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeAndTubeNamesFollowRealContents(GameTestHelper h) {
        h.assertTrue(name(new ItemStack(CbcGcModItems.SYRINGE.get())).equals("item.cbc_gc.syringe"),"empty name");
        h.assertTrue(name(syringe(blood(),java.util.List.of())).equals("item.cbc_gc.syringe.filled"),"blood name");
        h.assertTrue(name(syringe(null,java.util.List.of(trace("cough:1")))).equals("item.cbc_gc.syringe.pathogen"),"pathogen is not mislabeled blood");
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood());
        h.assertTrue(name(tube).equals("item.cbc_gc.test_tube.blood"),"tube blood name distinct from generic fluid/pathogen");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void pouringBloodPreservesDonorAllStrainsAndIndependentDirtyNeedle(GameTestHelper h) {
        var p=player(h);var blood=blood();var bloodTrace=trace("blood_transmission:3");var other=trace("cough:1");var needle=trace("blood_transmission:2");
        var syringe=syringe(blood,java.util.List.of(bloodTrace,other));syringe.set(CbcGcModDataComponents.DIRTY_NEEDLE,java.util.List.of(needle));
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"real hand-to-hand blood transfer");
        var tube=p.getOffhandItem();h.assertTrue(CbcGcTubePathogens.blood(tube).equals(blood),"donor type, UUID, color and collection time retained");
        h.assertTrue(CbcGcTubePathogens.contents(tube).equals(java.util.List.of(bloodTrace,other)),"all sample strains transferred, not just blood-route strains");
        h.assertTrue(CbcGcTubePathogens.residue(tube).equals(java.util.List.of(bloodTrace)),"only blood route leaves vessel residue");
        h.assertFalse(CbcGcSyringePathogens.filled(syringe),"source emptied");h.assertTrue(CbcGcSyringePathogens.needle(syringe).equals(java.util.List.of(needle)),"outside needle neither copied into blood nor sterilized");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void pathogenCanRoundtripThroughTubeWithoutBloodModuleOrDuplicateContent(GameTestHelper h) {
        var p=player(h);var trace=trace("cough:1");var original=syringe(null,java.util.List.of(trace));
        p.setItemInHand(InteractionHand.MAIN_HAND,original);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"pathogen can be poured back, not just blood");
        h.assertTrue(CbcGcTubePathogens.contents(p.getOffhandItem()).equals(java.util.List.of(trace)),"same pathogen identity/config");
        ready(p);h.assertTrue(CbcGcSyringePathogens.fillFromTube(p,InteractionHand.MAIN_HAND),"reverse transfer");
        h.assertTrue(CbcGcSyringePathogens.contents(p.getMainHandItem()).equals(java.util.List.of(trace)),"strain roundtrip");
        h.assertFalse(CbcGcTubePathogens.filled(p.getOffhandItem()),"tube content consumed once");h.assertTrue(CbcGcTubePathogens.residue(p.getOffhandItem()).isEmpty(),"no invented blood residue for non-blood pathogen");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void dirtyTubeContaminatesNextBloodThenSyringeAndRealInjection(GameTestHelper h) {
        var p=player(h);var trace=trace("blood_transmission:5");
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe(blood(),java.util.List.of(trace)));p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND);var tube=p.getOffhandItem();CbcGcTubePathogens.empty(tube);
        h.assertFalse(CbcGcTubePathogens.filled(tube),"empty residue is not a free sample");h.assertValueEqual(tube.getMaxStackSize(),1,"dirty empty tubes cannot blend into sterile stacks");
        var fresh=blood();p.setItemInHand(InteractionHand.MAIN_HAND,syringe(fresh,java.util.List.of()));ready(p);
        h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"new clean blood enters used vessel");
        tube=p.getOffhandItem();
        h.assertTrue(CbcGcTubePathogens.contents(tube).equals(java.util.List.of(trace)),"residue contaminates next actual content without infecting player by inventory storage");
        ready(p);h.assertTrue(CbcGcSyringePathogens.fillFromTube(p,InteractionHand.MAIN_HAND),"contaminated sample moves to syringe");
        h.assertTrue(CbcGcSyringeItem.sample(p.getMainHandItem()).equals(fresh),"new donor provenance is not replaced by old residue donor");
        h.assertTrue(CbcGcSyringePathogens.needle(p.getMainHandItem()).equals(java.util.List.of(trace)),"drawing contaminated contents also dirties the needle");
        var target=h.spawn(net.minecraft.world.entity.EntityType.COW,3,2,2);target.getRandom().setSeed(0);ready(p);
        h.assertTrue(CbcGcSyringePathogens.inject(p,target,InteractionHand.MAIN_HAND).consumesAction(),"real injection permitted");
        h.assertTrue(CbcGcTransmission.has(target,trace.strain(),System.currentTimeMillis()),"tube mediated blood infection reaches real target via unchanged 95 percent injection");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void equipmentAntisepticCleansOnlyAnEmptyDirtyTubeAndCostsOneBottle(GameTestHelper h) {
        var p=player(h);var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());tube.set(CbcGcModDataComponents.TUBE_RESIDUE,java.util.List.of(trace("blood_transmission:3")));CbcGcTubePathogens.updateStackSize(tube);
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood());p.setItemInHand(InteractionHand.OFF_HAND,tube);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.EQUIPMENT_ANTISEPTIC.get()));
        var antiseptic=(CbcGcEquipmentAntisepticItem)CbcGcModItems.EQUIPMENT_ANTISEPTIC.get();
        h.assertTrue(antiseptic.use(h.getLevel(),p,InteractionHand.MAIN_HAND).getResult()==InteractionResult.FAIL,"cannot sterilize infected blood in a full vessel");
        CbcGcTubePathogens.empty(tube);antiseptic.use(h.getLevel(),p,InteractionHand.MAIN_HAND);
        h.assertTrue(CbcGcTubePathogens.residue(tube).isEmpty(),"real antiseptic removes non-resistant residue");h.assertValueEqual(tube.getMaxStackSize(),1,"treated tube does not reveal outcome by stackability");
        h.assertTrue(p.getMainHandItem().is(Items.GLASS_BOTTLE),"one consumable spent, bottle returned");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void ordinaryFluidFillAndDrainDoNotLaunderTubeResidueOrLoseFluidTraceComponents(GameTestHelper h) {
        var trace=trace("blood_transmission:2");var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());tube.set(CbcGcModDataComponents.TUBE_RESIDUE,java.util.List.of(trace));CbcGcTubePathogens.updateStackSize(tube);
        var handler=CbcGcTestTubeItem.handler(tube);var water=new FluidStack(net.minecraft.world.level.material.Fluids.WATER,250);
        handler.fill(water,FluidAction.SIMULATE);h.assertFalse(CbcGcTubePathogens.filled(tube),"simulation cannot fill vessel");
        h.assertValueEqual(handler.fill(water,FluidAction.EXECUTE),250,"real full-volume fill");
        h.assertTrue(CbcGcTestTubeItem.fluid(tube).getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of()).equals(java.util.List.of(trace)),"residue enters new fluid components");
        var drained=handler.drain(250,FluidAction.EXECUTE);
        h.assertValueEqual(drained.getAmount(),250,"no fluid volume loss");h.assertTrue(drained.getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of()).equals(java.util.List.of(trace)),"fluid API keeps biological data in outgoing fluid");
        h.assertTrue(CbcGcTubePathogens.residue(tube).equals(java.util.List.of(trace)) && !CbcGcTubePathogens.filled(tube),"draining ordinary liquid is not sterilization");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fullDestinationAndNinthStrainAreRejectedWithoutMutatingEitherInput(GameTestHelper h) {
        var p=player(h);var source=syringe(blood(),java.util.List.of(trace("blood_transmission:1")));var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood());
        p.setItemInHand(InteractionHand.MAIN_HAND,source);p.setItemInHand(InteractionHand.OFF_HAND,tube);
        var before=source.copy();var old=tube.copy();h.assertFalse(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"no mixing into full tube");
        h.assertTrue(ItemStack.isSameItemSameComponents(before,source)&&ItemStack.isSameItemSameComponents(old,tube),"rejection is atomic");
        CbcGcTubePathogens.empty(tube);var residues=new java.util.ArrayList<CbcGcBioTrace>();for(int n=0;n<8;n++)residues.add(trace("blood_transmission:1"));tube.set(CbcGcModDataComponents.TUBE_RESIDUE,residues);
        h.assertFalse(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"ninth strain cannot be silently lost by bounded codec merge");h.assertTrue(CbcGcSyringePathogens.filled(source),"failed transfer retains entire source");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fillingFromTubeStackUsesExactlyOneGlassContainerEvenInCreative(GameTestHelper h) {
        var p=player(h);p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);var sample=blood();
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe(sample,java.util.List.of()));p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get(),16));
        h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"creative transfer still moves a real sample");
        h.assertValueEqual(p.getOffhandItem().getCount(),15,"exactly one empty tube consumed from stack");
        int specimens=0;for(int slot=0;slot<p.getInventory().getContainerSize();slot++) {
            var item=p.getInventory().getItem(slot);if(item.is(CbcGcModItems.TEST_TUBE) && sample.equals(CbcGcTubePathogens.blood(item)))specimens+=item.getCount();
        }
        h.assertValueEqual(specimens,1,"one filled tube, no creative cloning");h.assertFalse(CbcGcSyringePathogens.filled(p.getMainHandItem()),"real source consumed even in creative");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void realTubeUseTransfersBothWaysWhenSyringeIsInOtherHand(GameTestHelper h) {
        var p=player(h);var trace=trace("cough:1");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));p.setItemInHand(InteractionHand.OFF_HAND,syringe(null,java.util.List.of(trace)));
        var item=(CbcGcTestTubeItem)CbcGcModItems.TEST_TUBE.get();
        h.assertTrue(item.use(h.getLevel(),p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"actual right-click tube pours from offhand syringe");
        h.assertTrue(CbcGcTubePathogens.contents(p.getMainHandItem()).equals(java.util.List.of(trace)),"main-hand tube receives sample");
        ready(p);h.assertTrue(item.use(h.getLevel(),p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"same control fills empty offhand syringe back");
        h.assertTrue(CbcGcSyringePathogens.contents(p.getOffhandItem()).equals(java.util.List.of(trace)) && !CbcGcTubePathogens.filled(p.getMainHandItem()),"reverse transfer consumes tube once");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fullInventoryDropsExactlyOneFilledTubeWithoutLosingSample(GameTestHelper h) {
        var p=player(h);for(int n=0;n<36;n++)p.getInventory().setItem(n,new ItemStack(Items.STONE,64));
        var sample=blood();p.setItemInHand(InteractionHand.MAIN_HAND,syringe(sample,java.util.List.of()));p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get(),16));
        h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"full inventory does not block lossless transfer");
        int found=0;for(var entity:h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(3)))
            if(sample.equals(CbcGcTubePathogens.blood(entity.getItem())))found+=entity.getItem().getCount();
        h.assertValueEqual(found,1,"one actual filled tube dropped when no inventory slot is free");h.assertValueEqual(p.getOffhandItem().getCount(),15,"remaining glass conserved");
        h.assertFalse(CbcGcSyringePathogens.filled(p.getMainHandItem()),"source emptied once, no duplicate sample");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void tubeSampleAndResidueSurviveItemNbtAndActualNetworkCodec(GameTestHelper h) {
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());var sample=blood();var trace=trace("blood_transmission:3");
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,sample);tube.set(CbcGcModDataComponents.TUBE_CONTENTS,java.util.List.of(trace));tube.set(CbcGcModDataComponents.TUBE_RESIDUE,java.util.List.of(trace));CbcGcTubePathogens.updateStackSize(tube);
        var restored=ItemStack.parseOptional(h.getLevel().registryAccess(),(net.minecraft.nbt.CompoundTag)tube.save(h.getLevel().registryAccess()));
        h.assertTrue(ItemStack.isSameItemSameComponents(tube,restored),"actual NBT preserves independent donor/content/residue");
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),h.getLevel().registryAccess());
        try {ItemStack.STREAM_CODEC.encode(buf,tube);var decoded=ItemStack.STREAM_CODEC.decode(buf);h.assertTrue(ItemStack.isSameItemSameComponents(tube,decoded),"real slot packet codec preserves all new vessel state");}finally {buf.release();}
        h.succeed();
    }
}
