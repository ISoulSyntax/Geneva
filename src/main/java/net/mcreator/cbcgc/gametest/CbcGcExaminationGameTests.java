package net.mcreator.cbcgc.gametest;

import java.util.UUID;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.CbcGcExaminationActionPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcExaminationGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void thermometerNeedsGlassBlankAndCreateSpout(GameTestHelper h) {
        var level=h.getLevel();
        var input=CraftingInput.of(3,3,java.util.List.of(ItemStack.EMPTY,ItemStack.EMPTY,new ItemStack(Items.GLASS),
                ItemStack.EMPTY,new ItemStack(Items.GLASS),ItemStack.EMPTY,new ItemStack(Items.REDSTONE),ItemStack.EMPTY,ItemStack.EMPTY));
        var recipe=level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,level).orElseThrow().value();
        var blank=recipe.assemble(input,level.registryAccess());
        h.assertTrue(blank.is(CbcGcModItems.EMPTY_THERMOMETER) && !(blank.getItem() instanceof CbcGcDiagnosticItem),
                "crafting only makes an unusable blank");
        var alcohol=new net.neoforged.neoforge.fluids.FluidStack(net.mcreator.cbcgc.init.CbcGcModFluids.WOOD_ALCOHOL.get(),250);
        h.assertValueEqual(com.simibubi.create.content.fluids.spout.FillingBySpout.getRequiredAmountForItem(level,blank,alcohol),50,"spout charge");
        var filled=com.simibubi.create.content.fluids.spout.FillingBySpout.fillItem(level,50,blank,alcohol);
        h.assertTrue(blank.isEmpty() && filled.is(CbcGcModItems.THERMOMETER) && alcohol.getAmount()==200,
                "one blank and 50 mB produce the existing functional thermometer");
        h.succeed();
    }

    private record Fixture(ServerPlayer doctor,ServerPlayer patient) implements AutoCloseable {
        @Override public void close() {
            var s=CbcGcExaminations.current(doctor);
            if(s!=null)CbcGcExaminations.finish(doctor.server,s,false);
            CbcGcUnderarmThermometer.retrieve(doctor);CbcGcUnderarmThermometer.retrieve(patient);
        }
    }
    private static Fixture fixture(GameTestHelper h,Item item) {
        var d=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"exam-doctor"));
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"exam-patient"));
        var pos=h.absolutePos(new BlockPos(2,2,2));d.setPos(pos.getX(),pos.getY(),pos.getZ());p.setPos(pos.getX()+1,pos.getY(),pos.getZ());
        d.setOnGround(true);p.setOnGround(true);d.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
        return new Fixture(d,p);
    }
    private static CbcGcExaminations.Session request(Fixture f,int kind) {
        CbcGcExaminations.request(f.doctor,f.patient,InteractionHand.MAIN_HAND,kind);
        return CbcGcExaminations.current(f.doctor);
    }
    private static void accept(Fixture f,CbcGcExaminations.Session s) {
        CbcGcExaminations.action(f.patient,new CbcGcExaminationActionPayload(s.id(),0));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void examinationRequiresPatientsConsentNotDoctorsOwnAcceptPacket(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.STETHOSCOPE.get())) {
            var s=request(f,1);h.assertTrue(s!=null && !s.active(),"request is pending");
            CbcGcExaminations.action(f.doctor,new CbcGcExaminationActionPayload(s.id(),0));
            h.assertFalse(s.active(),"doctor cannot consent for another player");
            accept(f,s);h.assertTrue(s.active(),"patient may consent");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void eitherParticipantsMovementEndsAuscultation(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.STETHOSCOPE.get())) {
            var s=request(f,1);accept(f,s);
            f.patient.setPos(f.patient.getX()+.1,f.patient.getY(),f.patient.getZ());
            CbcGcExaminations.tickServer(f.doctor.server);
            h.assertTrue(CbcGcExaminations.current(f.doctor)==null,"patient movement stops examination");
            s=request(f,1);accept(f,s);
            f.doctor.setPos(f.doctor.getX()+.1,f.doctor.getY(),f.doctor.getZ());
            CbcGcExaminations.tickServer(f.doctor.server);
            h.assertTrue(CbcGcExaminations.current(f.doctor)==null,"doctor movement stops examination");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void examinationPrintConsumesPaperButDoesNotPrintHiddenFindings(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.STETHOSCOPE.get())) {
            f.doctor.getInventory().setItem(10,new ItemStack(Items.PAPER,2));
            var s=request(f,1);
            CbcGcExaminations.action(f.doctor,new CbcGcExaminationActionPayload(s.id(),2));
            h.assertValueEqual(f.doctor.getInventory().getItem(10).getCount(),2,"no printing before consent");
            accept(f,s);CbcGcExaminations.action(f.doctor,new CbcGcExaminationActionPayload(s.id(),2));
            h.assertValueEqual(f.doctor.getInventory().getItem(10).getCount(),1,"one clean paper consumed");
            ItemStack report=ItemStack.EMPTY;
            for(var stack:f.doctor.getInventory().items)if(CbcGcMedicalReport.get(stack).getBoolean("Diagnostic"))report=stack;
            h.assertFalse(report.isEmpty(),"blank form exists");
            var r=CbcGcMedicalReport.get(report);
            h.assertTrue(r.getString("Donor").equals(f.patient.getGameProfile().getName()),"actual patient recorded");
            h.assertFalse(r.contains("Observation") || r.contains("Checked") || r.contains("Modules"),"no hidden diagnostic answer");
            h.assertTrue(CbcGcLabJournalItem.validatedReport(f.doctor,report)!=null,"signed form accepted by journal");
            h.assertTrue(CbcGcExaminations.current(f.doctor).active(),"printing does not stop listening");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void thermometerTransfersOnlyOnConsentAndSprintingDropsItIntact(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            var s=request(f,0);
            h.assertTrue(f.doctor.getMainHandItem().is(CbcGcModItems.THERMOMETER),"instrument stays with doctor until consent");
            accept(f,s);
            h.assertTrue(f.doctor.getMainHandItem().isEmpty(),"instrument physically transferred once");
            h.assertTrue(CbcGcUnderarmThermometer.wearing(f.patient),"patient wears actual item outside inventory");
            h.assertTrue(f.patient.getMainHandItem().isEmpty(),"patient hand remains free");
            f.patient.setSprinting(true);CbcGcUnderarmThermometer.tickPlayer(f.patient);
            h.assertFalse(CbcGcUnderarmThermometer.wearing(f.patient),"sprinting removes underarm attachment");
            h.assertFalse(f.patient.getInventory().items.stream().anyMatch(stack->stack.is(CbcGcModItems.THERMOMETER)),"instrument is outside inventory");
            var dropped=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    f.patient.getBoundingBox().inflate(3),item->item.getItem().is(CbcGcModItems.THERMOMETER));
            h.assertTrue(dropped.stream().anyMatch(item->item.isAlive() && !item.onGround()),"intact thermometer exists in the air");
            h.assertTrue(CbcGcExaminations.current(f.doctor)==null,"broken measurement ends");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void ordinaryWalkingDoesNotInterruptThermometerAndCancelPreservesIt(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            var s=request(f,0);accept(f,s);
            f.patient.setPos(f.patient.getX()+1,f.patient.getY(),f.patient.getZ());
            CbcGcUnderarmThermometer.tickPlayer(f.patient);
            h.assertTrue(CbcGcUnderarmThermometer.wearing(f.patient),"walking allowed");
            CbcGcUnderarmThermometer.retrieve(f.patient);
            h.assertTrue(f.patient.getInventory().items.stream().anyMatch(stack->stack.is(CbcGcModItems.THERMOMETER)),"safe cancellation preserves thermometer");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void completedTemperaturePrintReturnsExactInstrumentAndAllowsCopies(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            var s=request(f,0);accept(f,s);
            for(int i=0;i<DiagnosticRules.MEASURE_TICKS;i++)CbcGcUnderarmThermometer.tickPlayer(f.patient);
            h.assertTrue(CbcGcExaminations.current(f.doctor)==null,"wearing does not occupy an examination session");
            h.assertTrue(CbcGcUnderarmThermometer.wearing(f.patient),"two minutes do not automatically extract thermometer");
            h.assertTrue(f.patient.getMainHandItem().isEmpty(),"hand remains free throughout");
            CbcGcUnderarmThermometer.retrieve(f.patient);
            ItemStack tool=ItemStack.EMPTY;
            for(var stack:f.patient.getInventory().items)if(stack.is(CbcGcModItems.THERMOMETER))tool=stack;
            h.assertTrue(CbcGcDiagnosticItem.data(tool).contains("Result"),"result stored on instrument");
            var input=CraftingInput.of(2,1,java.util.List.of(tool,new ItemStack(Items.PAPER)));
            var recipe=new CbcGcThermometerReportRecipe(CraftingBookCategory.MISC);
            h.assertTrue(recipe.matches(input,h.getLevel()),"completed measurement can be printed");
            var result=recipe.assemble(input,h.getLevel().registryAccess());
            h.assertTrue(CbcGcLabJournalItem.validatedReport(f.patient,result)!=null,"temperature report signed and journal compatible");
            var returned=recipe.getRemainingItems(input).getFirst();
            h.assertTrue(ItemStack.isSameItemSameComponents(tool,returned),"same thermometer returned without damage or lost result");
            h.assertTrue(recipe.matches(CraftingInput.of(2,1,java.util.List.of(returned,new ItemStack(Items.PAPER))),h.getLevel()),"copies remain possible");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void thermometerCannotPrintWhileMeasurementIsRunning(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            var s=request(f,0);accept(f,s);
            for(int i=0;i<10;i++)CbcGcUnderarmThermometer.tickPlayer(f.patient);
            CbcGcUnderarmThermometer.retrieve(f.patient);
            ItemStack tool=ItemStack.EMPTY;
            for(var stack:f.patient.getInventory().items)if(stack.is(CbcGcModItems.THERMOMETER))tool=stack;
            var recipe=new CbcGcThermometerReportRecipe(CraftingBookCategory.MISC);
            h.assertFalse(recipe.matches(CraftingInput.of(2,1,java.util.List.of(tool,new ItemStack(Items.PAPER))),h.getLevel()),"unfinished reading cannot become final report");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void diagnosticFormInkSurvivesJournalInsertionExtractionAndReinsertion(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.REFLEX_HAMMER.get())) {
            var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,f.doctor);
            var report=CbcGcDiagnosticReports.get(h.getLevel()).issue(f.patient,f.doctor,2,0);
            var sheet=CbcGcDiagnosticReports.paper(report);
            byte[] ink=new byte[CbcGcJournalDrawing.BYTES];ink[100]=17;
            CustomData.update(DataComponents.CUSTOM_DATA,sheet,root->root.putByteArray("cbc_gc_journal_ink",ink));
            var placement=new CbcGcJournalSheets.Placement(0,200,200,0,false);
            var id=CbcGcJournalSheets.insert(book,sheet,placement,h.getLevel().registryAccess());
            h.assertTrue(id.isPresent(),"diagnostic blank inserted");
            var extracted=CbcGcJournalSheets.extract(book,id.orElseThrow(),h.getLevel().registryAccess());
            var saved=extracted.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getByteArray("cbc_gc_journal_ink");
            h.assertTrue(java.util.Arrays.equals(ink,saved),"manual pencil marks preserved");
            h.assertTrue(CbcGcLabJournalItem.validatedReport(f.doctor,extracted)!=null,"ink does not invalidate printed identity");
            h.assertTrue(CbcGcJournalSheets.insert(book,extracted,placement,h.getLevel().registryAccess()).isPresent(),"marked form can be reinserted");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void patientCannotPrintDoctorsFormAndCancelledSessionCannotPrint(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.REFLEX_HAMMER.get())) {
            f.patient.getInventory().setItem(10,new ItemStack(Items.PAPER,3));
            f.doctor.getInventory().setItem(10,new ItemStack(Items.PAPER,3));
            var s=request(f,2);accept(f,s);
            CbcGcExaminations.action(f.patient,new CbcGcExaminationActionPayload(s.id(),2));
            h.assertValueEqual(f.patient.getInventory().getItem(10).getCount(),3,"patient cannot execute examiner print action");
            CbcGcExaminations.action(f.patient,new CbcGcExaminationActionPayload(s.id(),1));
            CbcGcExaminations.action(f.doctor,new CbcGcExaminationActionPayload(s.id(),2));
            h.assertValueEqual(f.doctor.getInventory().getItem(10).getCount(),3,"cancelled token cannot consume paper or print");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void thermometerUsesUnderarmSlotEvenWhenPatientInventoryIsFull(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            for(int i=0;i<36;i++)f.patient.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            var s=request(f,0);accept(f,s);
            h.assertTrue(f.doctor.getMainHandItem().isEmpty(),"placement frees physician hand");
            h.assertTrue(CbcGcUnderarmThermometer.wearing(f.patient),"attachment is independent of inventory capacity");
            h.assertTrue(CbcGcExaminations.current(f.doctor)==null,"consent window closes and frees examination session");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void selfExaminationNeedsNoOtherPlayersConsent(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.STETHOSCOPE.get())) {
            CbcGcExaminations.request(f.doctor,f.doctor,InteractionHand.MAIN_HAND,1);
            var s=CbcGcExaminations.current(f.doctor);
            h.assertTrue(s!=null && s.active(),"self examination starts immediately");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void takingTemperatureDoesNotAdvanceTheClock(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            var p=f.doctor;var tag=p.getPersistentData();
            tag.putDouble("cbc_gc_temperature",38.2);
            tag.putInt("cbc_gc_diagnostic_jump",p.tickCount);
            CbcGcExaminations.fever(p,3,200);
            for(int i=0;i<3;i++) {
                CbcGcExaminations.request(p,p,InteractionHand.MAIN_HAND,0);
                h.assertValueEqual(tag.getCompound(CbcGcUnderarmThermometer.KEY).getInt("Current"),382,"real initial reading");
                CbcGcUnderarmThermometer.tickPlayer(p);
                h.assertTrue(CbcGcUnderarmThermometer.retrieve(p),"old jump is ignored");
            }
            h.assertValueEqual(tag.getInt("cbc_gc_fever_remaining"),200,"no extra fever ticks");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=640)
    public static void pendingConsentCannotBeKeptAliveByExaminer(GameTestHelper h) {
        var f=fixture(h,CbcGcModItems.STETHOSCOPE.get());
        var s=request(f,1);
        for(int i=20;i<600;i+=20)
            h.runAfterDelay(i,()->CbcGcExaminations.action(f.doctor,new CbcGcExaminationActionPayload(s.id(),5)));
        h.runAfterDelay(605,()->{
            try(f) {
                accept(f,s);
                h.assertTrue(!s.active() && CbcGcExaminations.current(f.doctor)==null,"expired request frees both players");
                h.assertTrue(request(f,1)!=null,"new request accepted");
            }h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void repeatedThermometerRetrievalCannotDuplicateInstrument(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            CbcGcExaminations.request(f.doctor,f.doctor,InteractionHand.MAIN_HAND,0);
            h.assertTrue(f.doctor.getMainHandItem().isEmpty(),"self-placement frees hand");
            h.assertTrue(CbcGcUnderarmThermometer.retrieve(f.doctor),"first retrieval succeeds");
            h.assertFalse(CbcGcUnderarmThermometer.retrieve(f.doctor),"replayed retrieval has no item");
            int count=f.doctor.getInventory().items.stream().filter(s->s.is(CbcGcModItems.THERMOMETER)).mapToInt(ItemStack::getCount).sum();
            h.assertValueEqual(count,1,"exactly one instrument returned");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void underarmItemAndElapsedTimeSurvivePersistentDataRoundTrip(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            CbcGcExaminations.request(f.doctor,f.doctor,InteractionHand.MAIN_HAND,0);
            for(int i=0;i<100;i++)CbcGcUnderarmThermometer.tickPlayer(f.doctor);
            var saved=f.doctor.getPersistentData().getCompound(CbcGcUnderarmThermometer.KEY).copy();
            f.doctor.getPersistentData().remove(CbcGcUnderarmThermometer.KEY);
            f.doctor.getPersistentData().put(CbcGcUnderarmThermometer.KEY,saved);
            h.assertValueEqual(saved.getInt("Elapsed"),100,"only online ticks saved");
            h.assertTrue(CbcGcUnderarmThermometer.retrieve(f.doctor),"persisted instrument recoverable");
            h.assertFalse(CbcGcDiagnosticItem.data(f.doctor.getMainHandItem()).contains("Elapsed"),"no timer leaks to extracted item");
            h.assertFalse(CbcGcDiagnosticItem.data(f.doctor.getMainHandItem()).contains("Result"),"unfinished observation is not a final report");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void thermometerOnlyShattersOnLandingAndOnlyOnce(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(2,3,2));
        var item=new net.minecraft.world.entity.item.ItemEntity(h.getLevel(),pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                new ItemStack(CbcGcModItems.THERMOMETER.get()));
        h.getLevel().addFreshEntity(item);item.setOnGround(false);
        h.assertFalse(CbcGcThermometerImpact.shatterOnLanding(h.getLevel(),item),"airborne instrument does not shatter");
        h.assertTrue(item.isAlive(),"instrument remains intact before impact");
        item.setOnGround(true);
        h.assertTrue(CbcGcThermometerImpact.shatterOnLanding(h.getLevel(),item),"landing shatters instrument");
        h.assertFalse(item.isAlive(),"original entity retired");
        h.assertFalse(CbcGcThermometerImpact.shatterOnLanding(h.getLevel(),item),"repeated landing callback does nothing");
        int shards=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1),e->e.getItem().is(CbcGcModItems.THERMOMETER_SHARDS))
                .stream().mapToInt(e->e.getItem().getCount()).sum();
        h.assertValueEqual(shards,1,"exactly one set of shards");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void accidentalDropPreservesInstrumentDataBeforeImpact(GameTestHelper h) {
        try(var f=fixture(h,CbcGcModItems.THERMOMETER.get())) {
            f.doctor.getMainHandItem().set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Marked thermometer"));
            CbcGcExaminations.request(f.doctor,f.doctor,InteractionHand.MAIN_HAND,0);
            var dropped=CbcGcUnderarmThermometer.drop(f.doctor);
            h.assertTrue(dropped!=null && dropped.isAlive(),"intact item spawned");
            h.assertTrue(dropped.getItem().getHoverName().getString().equals("Marked thermometer"),"physical instrument retains its data");
            h.assertTrue(CbcGcUnderarmThermometer.drop(f.doctor)==null,"second detach cannot create another item");
        }h.succeed();
    }
}
