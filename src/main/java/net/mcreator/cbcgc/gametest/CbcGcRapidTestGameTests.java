package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcRapidTestGameTests {
    private static CbcGcBioTrace trace() {
        return new CbcGcBioTrace(UUID.randomUUID(),
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=cough:1",Long.MAX_VALUE);
    }
    private static ItemStack reference(CbcGcBioTrace... traces) {
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.TUBE_CONTENTS,List.of(traces));return tube;
    }
    private static ItemStack blood(GameTestHelper h,UUID... strains) {
        var donor=UUID.randomUUID();
        var id=CbcGcImmuneData.get(h.getLevel()).capture(donor,List.of(strains));
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.parse("minecraft:player"),
                donor,"Sample donor",0xA03030,42,Optional.of(id)));return tube;
    }
    private static ItemStack safeReference(GameTestHelper h,CbcGcBioTrace target) {
        return CbcGcSafeReferences.get(h.getLevel()).prepare(h.getLevel(),blood(h,target.strain()));
    }
    private static ServerPlayer player(GameTestHelper h) {
        return net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"rapid-tests"));
    }
    private static void use(GameTestHelper h,ServerPlayer p) {
        CbcGcModItems.RAPID_TEST.get().use(h.getLevel(),p,InteractionHand.MAIN_HAND);
    }
    private static ItemStack configure(GameTestHelper h,ServerPlayer p,CbcGcBioTrace target) {
        var kit=new ItemStack(CbcGcModItems.RAPID_TEST.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,kit);p.setItemInHand(InteractionHand.OFF_HAND,safeReference(h,target));
        p.setShiftKeyDown(true);use(h,p);p.setShiftKeyDown(false);return kit;
    }
    @GameTest(template="empty")
    public static void rapidReferenceRejectsMixedEmptyAndBloodSamples(GameTestHelper h) {
        var a=trace();var b=trace();
        h.assertTrue(CbcGcRapidTests.reference(safeReference(h,a)).isPresent(),"safe opaque reference accepted");
        h.assertTrue(CbcGcRapidTests.reference(reference(a)).isEmpty(),"live culture is not a calibration item");
        h.assertTrue(CbcGcRapidTests.reference(reference(a,b)).isEmpty(),"mixture cannot silently choose first");
        h.assertTrue(CbcGcRapidTests.reference(new ItemStack(CbcGcModItems.TEST_TUBE.get())).isEmpty(),"empty reference rejected");
        h.assertTrue(CbcGcRapidTests.reference(blood(h,a.strain())).isEmpty(),"blood cannot configure reference");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void targetedTestFindsOnlyReferenceAndDoesNotNeedBloodTransmission(GameTestHelper h) {
        var target=trace();var unrelated=trace();
        var token=CbcGcSafeReferences.token(safeReference(h,target)).orElseThrow();
        h.assertTrue(CbcGcRapidTests.detect(h.getLevel(),blood(h,target.strain(),unrelated.strain()),token).orElseThrow(),"target in mixed blood");
        h.assertFalse(CbcGcRapidTests.detect(h.getLevel(),blood(h,unrelated.strain()),token).orElseThrow(),"other strain is not target");
        h.assertFalse(CbcGcRapidTests.detect(h.getLevel(),blood(h),token).orElseThrow(),"valid blank specimen negative");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void invalidSnapshotIsNotReportedAsNegativeAndResidueCanContaminateSpecimen(GameTestHelper h) {
        var target=trace();var invalid=blood(h,target.strain());
        var token=CbcGcSafeReferences.token(safeReference(h,target)).orElseThrow();
        var original=CbcGcTubePathogens.blood(invalid);
        invalid.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(original.donorType(),UUID.randomUUID(),
                original.donorName(),original.rgb(),original.collectedAt(),original.snapshotId()));
        h.assertTrue(CbcGcRapidTests.detect(h.getLevel(),invalid,token).isEmpty(),"donor mismatch is invalid");
        var contaminated=blood(h);contaminated.set(CbcGcModDataComponents.TUBE_RESIDUE,List.of(target));
        h.assertTrue(CbcGcRapidTests.detect(h.getLevel(),contaminated,token).orElseThrow(),"contaminated specimen not declared negative");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void rapidKitIsSingleUseAndPrintsOneSignedJournalSheet(GameTestHelper h) {
        var p=player(h);var target=trace();var kit=configure(h,p,target);
        h.assertTrue(CbcGcRapidTestItem.data(kit).hasUUID("Target"),"configured via real use");
        h.assertTrue(p.getOffhandItem().is(CbcGcModItems.SAFE_REFERENCE),"reference retained");
        var tube=blood(h,target.strain());p.setItemInHand(InteractionHand.OFF_HAND,tube);use(h,p);
        var report=CbcGcRapidTestItem.data(kit).getCompound("Result");
        h.assertTrue(report.getBoolean("Detected"),"positive stored");
        h.assertTrue(CbcGcTubePathogens.blood(tube)!=null,"specimen retained");
        p.setItemInHand(InteractionHand.OFF_HAND,blood(h));use(h,p);
        h.assertTrue(CbcGcRapidTestItem.data(kit).getCompound("Result").equals(report),"used kit cannot retest");
        var drawn=new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA,drawn,root->root.putString("Ink","existing drawing"));
        p.setItemInHand(InteractionHand.OFF_HAND,drawn);use(h,p);
        h.assertValueEqual(drawn.getCount(),1,"existing drawing must not be consumed");
        h.assertFalse(CbcGcRapidTestItem.data(kit).getBoolean("Printed"),"drawing does not spend print allowance");
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER,3));use(h,p);use(h,p);
        h.assertValueEqual(p.getOffhandItem().getCount(),2,"one paper consumed even on repeated action");
        var sheets=p.getInventory().items.stream().filter(s->CbcGcRapidTests.isReport(CbcGcMedicalReport.get(s))).toList();
        h.assertValueEqual(sheets.size(),1,"one result sheet");
        var paper=sheets.getFirst();
        h.assertTrue(CbcGcLabJournalItem.validatedReport(p,paper)!=null,"journal accepts signed report");
        h.assertFalse(report.contains("Immune") || report.contains("Strains") || report.contains("Config"),"no unrelated or hidden data");
        var altered=paper.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,altered,root->root.getCompound(CbcGcMedicalReport.KEY).putBoolean("Detected",false));
        h.assertTrue(CbcGcLabJournalItem.validatedReport(p,altered)==null,"tampered answer rejected");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void calibrationRequiresSneakingAndInvalidSpecimenDoesNotSpendTest(GameTestHelper h) {
        var p=player(h);var target=trace();var kit=new ItemStack(CbcGcModItems.RAPID_TEST.get());
        var reference=safeReference(h,target);
        p.setItemInHand(InteractionHand.MAIN_HAND,kit);p.setItemInHand(InteractionHand.OFF_HAND,reference);
        use(h,p);
        h.assertFalse(CbcGcRapidTestItem.data(kit).hasUUID("Target"),"ordinary click cannot calibrate");
        p.setShiftKeyDown(true);use(h,p);p.setShiftKeyDown(false);
        var configured=kit.copy();
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(CbcGcModItems.TEST_TUBE.get()));use(h,p);
        h.assertTrue(ItemStack.isSameItemSameComponents(kit,configured),"invalid sample does not spend test");
        p.setItemInHand(InteractionHand.OFF_HAND,safeReference(h,trace()));p.setShiftKeyDown(true);use(h,p);
        h.assertTrue(CbcGcRapidTestItem.data(kit).getUUID("Target").equals(CbcGcSafeReferences.token(reference).orElseThrow()),"configured target cannot be overwritten");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void rapidSignatureSurvivesWorldDataRoundTripButNotAnotherWorld(GameTestHelper h) {
        var p=player(h);var target=trace();var sample=CbcGcTubePathogens.blood(blood(h,target.strain()));
        var storage=CbcGcDiagnosticReports.get(h.getLevel());
        var report=storage.issueRapid(sample,p,target.strain(),true);
        h.assertTrue(report.getLong("AnalyzedAtMillis")>0,"real test time saved");
        h.assertTrue(report.getLong("CollectedAtMillis")==CbcGcImmuneData.get(h.getLevel()).analyze(sample).orElseThrow().collectedAtMillis(),
                "collection time comes from blood snapshot, not test or printing");
        var alteredTime=report.copy();alteredTime.putLong("AnalyzedAtMillis",1);
        h.assertFalse(storage.validRapid(alteredTime),"test timestamp signed");
        alteredTime=report.copy();alteredTime.putLong("CollectedAtMillis",1);
        h.assertFalse(storage.validRapid(alteredTime),"collection timestamp signed");
        alteredTime=report.copy();alteredTime.remove("CollectedAtMillis");
        h.assertFalse(storage.validRapid(alteredTime),"partial timestamp pair rejected");
        var restored=CbcGcDiagnosticReports.load(storage.save(new net.minecraft.nbt.CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(restored.validRapid(report),"signature persisted");
        h.assertFalse(new CbcGcDiagnosticReports().validRapid(report),"foreign world cannot validate");
        var forged=report.copy();forged.putUUID("Target",UUID.randomUUID());
        h.assertFalse(storage.validRapid(forged),"target is signed");
        forged=report.copy();forged.putString("Hidden","extra");
        h.assertFalse(storage.validRapid(forged),"extra fields rejected");
        h.succeed();
    }
}
