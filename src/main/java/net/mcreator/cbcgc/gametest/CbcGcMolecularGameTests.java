package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcMolecularAnalyzerBlockEntity;
import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.menu.CbcGcMolecularAnalyzerMenu;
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
public final class CbcGcMolecularGameTests {
    private static CbcGcPathogenBlueprint blueprint() {
        return CbcGcPathogenBlueprint.parse("chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=cough:1").orElseThrow();
    }
    private static CbcGcInfection infection(UUID strain,long now){return CbcGcInfection.create(strain,blueprint(),now);}
    private static ItemStack blood(GameTestHelper h,UUID donor,List<CbcGcInfection> infections,long now,long worldTime) {
        var id=CbcGcImmuneData.get(h.getLevel()).captureQuantified(donor,infections,Map.of(),now,worldTime);
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.parse("minecraft:player"),donor,
                "Molecular donor",0xAA0000,1,Optional.of(id)));return tube;
    }
    private static ItemStack blood(GameTestHelper h,UUID target) {
        long now=System.currentTimeMillis();return blood(h,UUID.randomUUID(),List.of(infection(target,now)),now,6000);
    }
    private static ItemStack reference(GameTestHelper h,ItemStack tube){return CbcGcSafeReferences.get(h.getLevel()).prepare(h.getLevel(),tube);}
    private record Fixture(CbcGcMolecularAnalyzerBlockEntity machine,ServerPlayer player,CbcGcMolecularAnalyzerMenu menu,UUID target){}
    private static Fixture fixture(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.MOLECULAR_ANALYZER.get().defaultBlockState());
        var machine=(CbcGcMolecularAnalyzerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"molecular-tests"));
        player.setPos(machine.getBlockPos().getX()+.5,machine.getBlockPos().getY()+1,machine.getBlockPos().getZ()+.5);
        var menu=new CbcGcMolecularAnalyzerMenu(1,player.getInventory(),machine);player.containerMenu=menu;
        var target=UUID.randomUUID();var tube=blood(h,target);
        machine.setItem(0,tube);machine.setItem(1,reference(h,tube));
        machine.setItem(2,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),3));
        machine.setItem(3,new ItemStack(Items.PAPER,3));
        return new Fixture(machine,player,menu,target);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void molecularMachinePaysOnceLocksInputsAndProducesSignedJournalResult(GameTestHelper h) {
        var f=fixture(h);var sample=f.machine.getItem(0).copy();var ref=f.machine.getItem(1).copy();
        h.assertTrue(f.menu.clickMenuButton(f.player,0),"paid analysis starts through menu");
        h.assertFalse(f.menu.clickMenuButton(f.player,0),"cannot double start");
        h.assertValueEqual(f.machine.getItem(2).getCount(),2,"one kit consumed");
        h.assertValueEqual(f.machine.getItem(3).getCount(),2,"one paper consumed");
        h.assertTrue(f.machine.removeItem(0,1).isEmpty() && f.machine.removeItem(1,1).isEmpty(),"sample and target locked");
        h.assertTrue(f.machine.getItem(4).isEmpty(),"no early result");
        f.machine.setSpeed(0);f.machine.serverTick();h.assertValueEqual(f.machine.data.get(0),0,"pause without drive");
        f.machine.setSpeed(128);f.machine.serverTick();f.machine.serverTick();
        var saved=f.machine.saveWithoutMetadata(h.getLevel().registryAccess());
        f.machine.loadWithComponents(saved,h.getLevel().registryAccess());f.machine.setSpeed(256);
        h.assertValueEqual(f.machine.data.get(0),1,"progress persisted");
        for(int i=1;i<CbcGcMolecularAnalyzerBlockEntity.WORK_TICKS;i++)f.machine.serverTick();
        h.assertFalse(f.machine.working(),"analysis finishes");
        var paper=f.machine.getItem(4);var report=CbcGcMedicalReport.get(paper);
        h.assertTrue(CbcGcMolecularAnalysis.isReport(report),"quantitative sheet produced");
        h.assertValueEqual(report.getInt("Units"),25000,"frozen initial host load");
        h.assertTrue(CbcGcLabJournalItem.validatedReport(f.player,paper)!=null,"journal accepts signed sheet");
        h.assertTrue(report.getLong("CollectedWorldTime")==6000,"collection world time frozen");
        h.assertTrue(ItemStack.isSameItemSameComponents(sample,f.machine.getItem(0)),"blood preserved");
        h.assertTrue(ItemStack.isSameItemSameComponents(ref,f.machine.getItem(1)),"reference preserved");
        h.assertFalse(f.menu.clickMenuButton(f.player,0),"full output prevents another payment");
        h.assertFalse(report.contains("Strains") || report.contains("Immune") || report.contains("Treatment") || report.contains("Config"),"no hidden list or verdict");
        h.assertValueEqual(CbcGcMolecularAnalysis.lines(report).size(),6,"printed result has no comparison instruction");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oldSamplesRemainValidForOldAnalysisButCannotInventHistoricalQuantity(GameTestHelper h) {
        var f=fixture(h);var target=f.target;var donor=UUID.randomUUID();var store=CbcGcImmuneData.get(h.getLevel());
        var id=store.capture(donor,List.of(target));
        var old=new ItemStack(CbcGcModItems.TEST_TUBE.get());old.set(CbcGcModDataComponents.BLOOD_SAMPLE,
                new CbcGcBloodSample(ResourceLocation.parse("minecraft:player"),donor,"Old donor",0xAA0000,1,Optional.of(id)));
        h.assertTrue(store.analyze(CbcGcTubePathogens.blood(old)).isPresent(),"old diagnostic snapshot not broken");
        h.assertTrue(CbcGcMolecularAnalysis.inspect(h.getLevel(),old,f.machine.getItem(1)).failure()
                ==CbcGcMolecularAnalysis.Failure.LEGACY,"legacy blood has a specific explanation");
        f.machine.setItem(0,old);h.assertFalse(f.machine.activate(f.player),"unknown historical quantity rejected");
        h.assertValueEqual(f.machine.getItem(2).getCount(),3,"legacy failure costs no kit");
        h.assertValueEqual(f.machine.getItem(3).getCount(),3,"legacy failure costs no paper");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void mixedBloodReturnsOnlySelectedTargetAndTrueZeroForAbsentTarget(GameTestHelper h) {
        long now=System.currentTimeMillis();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var mixed=blood(h,UUID.randomUUID(),List.of(infection(a,now),infection(b,now)),now,10);
        var ref=reference(h,mixed);var token=CbcGcSafeReferences.token(ref).orElseThrow();
        var target=CbcGcSafeReferences.get(h.getLevel()).target(token).orElseThrow();
        h.assertValueEqual(CbcGcMolecularAnalysis.measure(h.getLevel(),mixed,ref).orElseThrow(),25000,"one selected quantity");
        var onlyOther=blood(h,target.equals(a)?b:a);
        h.assertValueEqual(CbcGcMolecularAnalysis.measure(h.getLevel(),onlyOther,ref).orElseThrow(),0,"unrelated infection is not measured");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void quantitiesAreFrozenAcrossNewDonorStateAndSavedDataReload(GameTestHelper h) {
        long now=System.currentTimeMillis();var target=UUID.randomUUID();var donor=UUID.randomUUID();
        var early=blood(h,donor,List.of(infection(target,now)),now,6000);var ref=reference(h,early);
        var progressed=infection(target,now).debugElapse(60*60*1000L);
        for(int i=0;i<60;i++)progressed=progressed.advance(now,20,0).state();
        var later=blood(h,donor,List.of(progressed),now,18000);
        int first=CbcGcMolecularAnalysis.measure(h.getLevel(),early,ref).orElseThrow();
        int second=CbcGcMolecularAnalysis.measure(h.getLevel(),later,ref).orElseThrow();
        h.assertTrue(first!=second,"new samples can be compared numerically");
        h.assertValueEqual(CbcGcMolecularAnalysis.measure(h.getLevel(),early,ref).orElseThrow(),first,"old tube unchanged");
        var store=CbcGcImmuneData.get(h.getLevel());
        var restored=CbcGcImmuneData.load(store.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertValueEqual(restored.molecularLoad(CbcGcTubePathogens.blood(early),target).orElseThrow(),first,"early quantity persisted");
        h.assertValueEqual(restored.molecularLoad(CbcGcTubePathogens.blood(later),target).orElseThrow(),second,"later quantity persisted");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void badReferenceMismatchedDonorAndUnquantifiedContaminationAreNotZero(GameTestHelper h) {
        var f=fixture(h);var ref=f.machine.getItem(1);var sample=f.machine.getItem(0).copy();
        h.assertTrue(CbcGcMolecularAnalysis.measure(h.getLevel(),sample,new ItemStack(CbcGcModItems.SAFE_REFERENCE.get())).isEmpty(),"unknown reference invalid");
        h.assertTrue(CbcGcMolecularAnalysis.inspect(h.getLevel(),sample,new ItemStack(CbcGcModItems.SAFE_REFERENCE.get())).failure()
                ==CbcGcMolecularAnalysis.Failure.REFERENCE,"unprepared reference distinguished from old blood");
        var blood=CbcGcTubePathogens.blood(sample);
        sample.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(blood.donorType(),UUID.randomUUID(),blood.donorName(),
                blood.rgb(),blood.collectedAt(),blood.snapshotId()));
        h.assertTrue(CbcGcMolecularAnalysis.measure(h.getLevel(),sample,ref).isEmpty(),"donor mismatch invalid");
        h.assertTrue(CbcGcMolecularAnalysis.inspect(h.getLevel(),sample,ref).failure()==CbcGcMolecularAnalysis.Failure.SAMPLE,
                "unverifiable sample distinguished from legacy quantity");
        long now=System.currentTimeMillis();var contaminated=blood(h,UUID.randomUUID(),List.of(),now,100);
        contaminated.set(CbcGcModDataComponents.TUBE_RESIDUE,List.of(new CbcGcBioTrace(f.target,blueprint().config(),Long.MAX_VALUE)));
        h.assertTrue(CbcGcMolecularAnalysis.measure(h.getLevel(),contaminated,ref).isEmpty(),"unknown amount of added material not misreported as zero");
        h.assertTrue(CbcGcMolecularAnalysis.inspect(h.getLevel(),contaminated,ref).failure()==CbcGcMolecularAnalysis.Failure.CONTAMINATION,
                "unknown added quantity has a specific explanation");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void molecularSignatureCoversValueTargetTimesAndRejectsExtraFields(GameTestHelper h) {
        var f=fixture(h);f.machine.activate(f.player);f.machine.setSpeed(256);
        for(int i=0;i<CbcGcMolecularAnalyzerBlockEntity.WORK_TICKS;i++)f.machine.serverTick();
        var paper=f.machine.getItem(4);var report=CbcGcMedicalReport.get(paper);
        var store=CbcGcDiagnosticReports.get(h.getLevel());
        var restored=CbcGcDiagnosticReports.load(store.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(restored.validMolecular(report),"signature survives reload");
        var source=CbcGcImmuneData.get(h.getLevel()).snapshot(report.getUUID("Specimen")).orElseThrow();
        h.assertTrue(report.getLong("CollectedAtMillis")==source.collectedAtMillis(),"real collection time comes from frozen specimen");
        h.assertTrue(report.getLong("AnalyzedAtMillis")>0,"real analysis time recorded");
        var alteredTime=report.copy();alteredTime.putLong("CollectedAtMillis",1);
        h.assertFalse(store.validMolecular(alteredTime),"real collection time signed");
        alteredTime=report.copy();alteredTime.putLong("AnalyzedAtMillis",1);
        h.assertFalse(store.validMolecular(alteredTime),"real analysis time signed");
        alteredTime=report.copy();alteredTime.remove("AnalyzedAtMillis");
        h.assertFalse(store.validMolecular(alteredTime),"partial real timestamps rejected");
        h.assertFalse(new CbcGcDiagnosticReports().validMolecular(report),"foreign world rejected");
        var changed=report.copy();changed.putInt("Units",99999);h.assertFalse(store.validMolecular(changed),"value signed");
        changed=report.copy();changed.putUUID("Target",UUID.randomUUID());h.assertFalse(store.validMolecular(changed),"reference signed");
        changed=report.copy();changed.putLong("CollectedWorldTime",0);h.assertFalse(store.validMolecular(changed),"collection time signed");
        changed=report.copy();changed.putString("Treatment","working");h.assertFalse(store.validMolecular(changed),"extra verdict rejected");
        var forged=paper.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,forged,root->root.getCompound(CbcGcMedicalReport.KEY).putInt("Units",1));
        h.assertTrue(CbcGcLabJournalItem.validatedReport(f.player,forged)==null,"journal rejects forged quantity");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void missingPaperAndExistingDrawingsDoNotSpendReagents(GameTestHelper h) {
        var f=fixture(h);f.machine.removeItem(3,64);
        h.assertFalse(f.machine.activate(f.player),"missing paper rejected");
        var drawn=new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA,drawn,root->root.putString("Ink","existing notes"));
        h.assertFalse(CbcGcMolecularAnalyzerBlockEntity.accepts(3,drawn),"drawings not accepted as blank paper");
        h.assertValueEqual(f.machine.getItem(2).getCount(),3,"no charge");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void emptyHealthySnapshotIsCompleteButEmptyReferenceIsNotUniversal(GameTestHelper h) {
        long now=System.currentTimeMillis();var empty=blood(h,UUID.randomUUID(),List.of(),now,100);
        var f=fixture(h);
        h.assertValueEqual(CbcGcMolecularAnalysis.measure(h.getLevel(),empty,f.machine.getItem(1)).orElseThrow(),0,"known target absent");
        var emptyRef=reference(h,empty);
        h.assertTrue(CbcGcMolecularAnalysis.measure(h.getLevel(),f.machine.getItem(0),emptyRef).isEmpty(),"no target is not a universal negative");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void realBloodDrawCapturesQuantitativeDataWithoutChangingSyringeControls(GameTestHelper h) {
        var f=fixture(h);var player=f.player;player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        long now=System.currentTimeMillis();var target=UUID.randomUUID();
        CbcGcInfections.transmit(player,infection(target,now),now);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        var syringe=(CbcGcSyringeItem)CbcGcModItems.SYRINGE.get();
        h.assertTrue(syringe.draw(player,player,InteractionHand.MAIN_HAND).consumesAction(),"existing draw succeeds");
        var sample=CbcGcSyringeItem.sample(player.getMainHandItem());
        h.assertTrue(CbcGcImmuneData.get(h.getLevel()).molecularLoad(sample,target).orElseThrow()>0,"real draw froze load");
        h.assertTrue(CbcGcImmuneData.get(h.getLevel()).molecularTime(sample).isPresent(),"real draw froze world time");
        CbcGcInfections.clear(player,null,now);
        h.assertTrue(CbcGcImmuneData.get(h.getLevel()).molecularLoad(sample,target).orElseThrow()>0,"donor recovery does not rewrite specimen");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breakingWorkingAnalyzerNeverDropsUnfinishedResult(GameTestHelper h) {
        var f=fixture(h);f.machine.activate(f.player);var pos=f.machine.getBlockPos();
        h.getLevel().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        var dropped=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(1));
        h.assertTrue(dropped.stream().anyMatch(e->e.getItem().is(CbcGcModItems.SAFE_REFERENCE)),"original reference returned");
        h.assertFalse(dropped.stream().anyMatch(e->CbcGcMolecularAnalysis.isReport(CbcGcMedicalReport.get(e.getItem()))),"unfinished form not dropped");
        h.succeed();
    }
}
