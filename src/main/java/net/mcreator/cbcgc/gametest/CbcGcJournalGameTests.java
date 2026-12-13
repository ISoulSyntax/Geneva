package net.mcreator.cbcgc.gametest;

import com.mojang.authlib.GameProfile;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcLabJournalItem;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcJournalGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void drawingOnPhysicalPaperSurvivesMoveExtractionAndReinsertion(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"paper-drawing"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,player);
        player.setItemInHand(InteractionHand.MAIN_HAND,book);
        var id=CbcGcLabJournalItem.data(book).getUUID("Id");
        var storage=net.mcreator.cbcgc.bio.CbcGcImmuneData.get(h.getLevel());
        var snapshot=storage.capture(player.getUUID(),java.util.List.of());
        var blood=new net.mcreator.cbcgc.bio.CbcGcBloodSample(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"),
                player.getUUID(),"donor",0xAA0000,1,java.util.Optional.of(snapshot));
        var paper=net.mcreator.cbcgc.bio.CbcGcMedicalReport.create(blood,storage.analyze(blood).orElseThrow());
        var placement=new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(2,300,400,7,false);
        var note=net.mcreator.cbcgc.bio.CbcGcJournalSheets.insert(book,paper,placement,player.registryAccess()).orElseThrow();
        var menu=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(5,player.getInventory(),InteractionHand.MAIN_HAND,id,CbcGcLabJournalItem.data(book));
        player.containerMenu=menu;
        var stroke=java.util.List.of(new net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment(50,50,90,90));
        h.assertFalse(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,3,1,false,stroke,note)),"wrong sheet page rejected");
        h.assertTrue(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,2,2,false,stroke,note)),"drawing on paper accepted");
        var drawn=net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(CbcGcLabJournalItem.data(book),2,note);
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalDrawing.pixel(drawn,70,70),"paper has graphite");
        h.assertFalse(net.mcreator.cbcgc.bio.CbcGcJournalDrawing.pixel(
                net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(CbcGcLabJournalItem.data(book),2),70,70),"page untouched");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalSheets.move(book,note,
                new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(4,700,400,-12,false)),"move with drawing");
        var restored=ItemStack.parseOptional(player.registryAccess(),(net.minecraft.nbt.CompoundTag)book.save(player.registryAccess()));
        var extracted=net.mcreator.cbcgc.bio.CbcGcJournalSheets.extract(restored,note,player.registryAccess());
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(paper).equals(
                net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(extracted)),"printing unchanged");
        var newId=net.mcreator.cbcgc.bio.CbcGcJournalSheets.insert(restored,extracted,placement,player.registryAccess()).orElseThrow();
        h.assertTrue(java.util.Arrays.equals(drawn,net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(
                CbcGcLabJournalItem.data(restored),2,newId)),"drawing follows extracted and reinserted paper");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void drawingUpdatesDoNotReequipSamePhysicalJournal(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"steady-journal"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,player);
        var before=book.copy();var tag=CbcGcLabJournalItem.data(book);
        var pixels=new byte[net.mcreator.cbcgc.bio.CbcGcJournalDrawing.BYTES];pixels[0]=1;
        net.mcreator.cbcgc.bio.CbcGcJournalDrawing.write(tag,0,pixels);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                book,root->root.put("cbc_gc_journal",tag));
        var item=book.getItem();
        h.assertFalse(item.shouldCauseReequipAnimation(before,book,false),"same physical book stays steady on drawing update");
        h.assertTrue(item.shouldCauseReequipAnimation(before,book,true),"slot change keeps normal animation");
        var other=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(other,player);
        h.assertTrue(item.shouldCauseReequipAnimation(before,other,false),"different physical book keeps animation");
        h.assertTrue(item.shouldCauseReequipAnimation(before,new ItemStack(net.minecraft.world.item.Items.STICK),false),"different item keeps animation");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void drawingsSurviveSerializationAndTransferToAnotherReader(GameTestHelper h) {
        var first=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"drawing-owner"));
        var second=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"drawing-reader"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,first);
        first.setItemInHand(InteractionHand.MAIN_HAND,book);
        var id=CbcGcLabJournalItem.data(book).getUUID("Id");
        var menu=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(5,first.getInventory(),InteractionHand.MAIN_HAND,id,CbcGcLabJournalItem.data(book));
        first.containerMenu=menu;
        var stroke=java.util.List.of(new net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment(10,10,90,90));
        h.assertTrue(menu.draw(first,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,2,1,false,stroke)),"draw accepted");
        h.assertFalse(menu.draw(first,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,2,1,true,stroke)),"stale erase rejected");
        var saved=(net.minecraft.nbt.CompoundTag)book.save(h.getLevel().registryAccess());
        var restored=ItemStack.parseOptional(h.getLevel().registryAccess(),saved);
        menu.removed(first);first.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        second.setItemInHand(InteractionHand.MAIN_HAND,restored);
        var reopened=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(6,second.getInventory(),InteractionHand.MAIN_HAND,id,CbcGcLabJournalItem.data(restored));
        second.containerMenu=reopened;
        var bytes=net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(reopened.journalData(),2);
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalDrawing.pixel(bytes,50,50),"another reader sees persisted graphite");
        h.assertFalse(net.mcreator.cbcgc.bio.CbcGcJournalDrawing.pixel(
                net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(reopened.journalData(),3),50,50),"new page is blank");
        h.assertTrue(reopened.draw(second,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(6,id,2,1,true,stroke)),"another reader can erase");
        h.assertFalse(net.mcreator.cbcgc.bio.CbcGcJournalDrawing.pixel(
                net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(CbcGcLabJournalItem.data(restored),2),50,50),"eraser saved on physical item");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void drawingRejectsWrongBookMenuPageAndCoordinates(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"drawing-validation"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,player);
        player.setItemInHand(InteractionHand.MAIN_HAND,book);
        var id=CbcGcLabJournalItem.data(book).getUUID("Id");
        var menu=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(5,player.getInventory(),InteractionHand.MAIN_HAND,id,CbcGcLabJournalItem.data(book));
        player.containerMenu=menu;
        var stroke=java.util.List.of(new net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment(1,1,2,2));
        h.assertFalse(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(4,id,0,1,false,stroke)),"wrong container rejected");
        h.assertFalse(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,UUID.randomUUID(),0,1,false,stroke)),"wrong book rejected");
        h.assertFalse(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,32,1,false,stroke)),"invalid page rejected");
        h.assertFalse(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,0,1,false,
                java.util.List.of(new net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment(-1,0,1,1)))),"outside page rejected");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        h.assertFalse(menu.draw(player,new net.mcreator.cbcgc.network.CbcGcJournalDrawPayload(5,id,0,1,false,stroke)),"no held journal rejected");
        h.assertTrue(CbcGcLabJournalItem.data(book).getCompound("Drawings").isEmpty(),"rejections did not change item");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void turningPagesSavesOnlyTheFinalBookmarkOnClose(GameTestHelper h) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"bookmark"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,p);
        p.setItemInHand(InteractionHand.MAIN_HAND,book);
        var before=book.copy();var tag=CbcGcLabJournalItem.data(book);
        var menu=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(1,p.getInventory(),InteractionHand.MAIN_HAND,tag.getUUID("Id"),tag);
        p.containerMenu=menu;
        for(int page:new int[]{4,10,6})
            h.assertTrue(menu.sheetAction(p,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,4,new UUID(0,0),page,0,0,0,false)),"turn");
        h.assertTrue(ItemStack.isSameItemSameComponents(before,book),"no vanilla item changes per page");
        menu.removed(p);
        h.assertValueEqual(CbcGcLabJournalItem.data(book).getInt("CurrentPage"),6,"final bookmark persisted");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalTransferUsesCursorAndValidatesPinnedState(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"sheet-transfer"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,player);
        player.setItemInHand(InteractionHand.MAIN_HAND,book);var id=CbcGcLabJournalItem.data(book).getUUID("Id");
        var menu=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(1,player.getInventory(),InteractionHand.MAIN_HAND,id,CbcGcLabJournalItem.data(book));
        player.containerMenu=menu;
        var storage=net.mcreator.cbcgc.bio.CbcGcImmuneData.get(h.getLevel());
        var snapshot=storage.capture(player.getUUID(),java.util.List.of());
        var blood=new net.mcreator.cbcgc.bio.CbcGcBloodSample(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"),
                player.getUUID(),"donor",0xAA0000,1,java.util.Optional.of(snapshot));
        var sheet=net.mcreator.cbcgc.bio.CbcGcMedicalReport.create(blood,storage.analyze(blood).orElseThrow());
        var original=sheet.copy();menu.setCarried(sheet);
        var zero=new UUID(0,0);
        h.assertTrue(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,0,zero,2,300,400,7,false)),
                "placing transfers real cursor sheet");
        h.assertTrue(menu.getCarried().isEmpty(),"cursor consumed exactly once");
        var notes=CbcGcLabJournalItem.data(book).getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND);
        h.assertValueEqual(notes.size(),1,"one stored physical note");
        var note=notes.getCompound(0).getUUID("Id");
        h.assertTrue(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,1,note,3,750,500,7,false,850,2)),"newer move accepted");
        h.assertFalse(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,1,note,2,100,100,7,false,700,1)),"stale move rejected");
        var afterMove=CbcGcLabJournalItem.data(book).getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
        h.assertTrue(afterMove.getInt("Page")==3 && afterMove.getInt("X")==750 && afterMove.getInt("Scale")==850,"stale move cannot overwrite latest placement");
        h.assertTrue(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,2,note,2,300,400,7,true)),"pin permitted");
        h.assertFalse(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,1,note,2,200,200,0,false,700,3)),"server rejects moving a pinned sheet");
        h.assertFalse(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,3,note,2,300,400,7,false)),"pinned note cannot be removed");
        h.assertTrue(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,2,note,2,300,400,7,false)),"unpin permitted");
        h.assertTrue(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,3,note,2,300,400,7,false)),"unpin then extract");
        h.assertTrue(ItemStack.isSameItemSameComponents(menu.getCarried(),original),"same sheet returned to cursor");
        h.assertFalse(menu.sheetAction(player,new net.mcreator.cbcgc.network.CbcGcJournalSheetPayload(1,3,note,2,300,400,7,false)),"cannot duplicate");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalSheetsKeepPagePositionAndCannotDuplicate(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"archive"));
        var journal=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(journal,player);
        var storage=net.mcreator.cbcgc.bio.CbcGcImmuneData.get(h.getLevel());
        var snapshot=storage.capture(player.getUUID(),java.util.List.of());
        var sample=new net.mcreator.cbcgc.bio.CbcGcBloodSample(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"),
                player.getUUID(),"donor",0xAA0000,1,java.util.Optional.of(snapshot));
        var sheet=net.mcreator.cbcgc.bio.CbcGcMedicalReport.create(sample,storage.analyze(sample).orElseThrow());
        var placement=new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(2,100,900,-7,false);
        var id=net.mcreator.cbcgc.bio.CbcGcJournalSheets.insert(journal,sheet,placement,h.getLevel().registryAccess()).orElseThrow();
        var notes=CbcGcLabJournalItem.data(journal).getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND);
        h.assertValueEqual(notes.getCompound(0).getInt("Page"),2,"page is stored on journal");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalSheets.pin(journal,id,true),"sheet pinned");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalSheets.extract(journal,id,h.getLevel().registryAccess()).isEmpty(),"pinned sheet cannot be extracted");
        h.assertFalse(net.mcreator.cbcgc.bio.CbcGcJournalSheets.move(journal,id,placement),"pinned sheet cannot move");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalSheets.pin(journal,id,false),"sheet unpinned");
        var next=new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(3,800,50,12,false,850);
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalSheets.move(journal,id,next),"sheet moved to another page");
        var saved=journal.save(h.getLevel().registryAccess());
        var reloaded=ItemStack.parseOptional(h.getLevel().registryAccess(),(net.minecraft.nbt.CompoundTag)saved);
        var savedNote=CbcGcLabJournalItem.data(reloaded).getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
        h.assertTrue(savedNote.getInt("Page")==3 && savedNote.getInt("X")==800 && savedNote.getInt("Angle")==12,"placement survives item serialization");
        h.assertValueEqual(savedNote.getInt("Scale"),850,"sheet scale survives item serialization");
        var returned=net.mcreator.cbcgc.bio.CbcGcJournalSheets.extract(reloaded,id,h.getLevel().registryAccess());
        h.assertTrue(ItemStack.isSameItemSameComponents(returned,sheet),"real sheet and its data are returned");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcJournalSheets.extract(reloaded,id,h.getLevel().registryAccess()).isEmpty(),"sheet extracted only once");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void journalCopiesRealReportsWithoutConsumingPaper(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"researcher"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(book,player);
        player.setItemInHand(InteractionHand.MAIN_HAND,book);
        var id=CbcGcLabJournalItem.data(book).getUUID("Id");
        var storage=net.mcreator.cbcgc.bio.CbcGcImmuneData.get(h.getLevel());
        var strain=UUID.randomUUID();storage.registerNewStrain(strain);
        var snapshot=storage.capture(player.getUUID(),java.util.List.of(strain));
        var sample=new net.mcreator.cbcgc.bio.CbcGcBloodSample(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"),
                player.getUUID(),"donor",0xAA0000,1,java.util.Optional.of(snapshot));
        var sheet=net.mcreator.cbcgc.bio.CbcGcMedicalReport.create(sample,storage.analyze(sample).orElseThrow());
        var menu=new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(1,player.getInventory(),InteractionHand.MAIN_HAND,id,CbcGcLabJournalItem.data(book));
        player.containerMenu=menu;
        h.assertTrue(menu.getSlot(0).mayPlace(sheet),"printed sheet can be dragged to journal slot");
        h.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(net.minecraft.world.item.Items.PAPER)),"blank paper cannot be imported");
        menu.getSlot(0).set(sheet);
        h.assertTrue(CbcGcLabJournalItem.importReport(player,InteractionHand.MAIN_HAND,id,menu.getSlot(0).getItem()),"report copied to journal");
        h.assertTrue(CbcGcLabJournalItem.data(book).getCompound("Reports").contains(snapshot.toString()),"snapshot stored on this journal");
        h.assertFalse(menu.getSlot(0).getItem().isEmpty(),"sheet is not consumed");
        h.assertFalse(CbcGcLabJournalItem.importReport(player,InteractionHand.MAIN_HAND,UUID.randomUUID(),sheet),"wrong journal rejected");
        var report=net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(sheet);report.putString("Immune","forged");
        var forged=sheet.copy();
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,forged,
                root->root.put(net.mcreator.cbcgc.bio.CbcGcMedicalReport.KEY,report));
        h.assertFalse(CbcGcLabJournalItem.importReport(player,InteractionHand.MAIN_HAND,id,forged),"forged data rejected");
        var expectedSheet=sheet.copy();
        menu.removed(player);
        h.assertTrue(menu.getSlot(0).getItem().isEmpty(),"closing returns paper rather than retaining it in transient menu");
        h.assertTrue(player.getInventory().contains(expectedSheet),"paper remains in player inventory");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void journalOwnerAndNamesBelongToTheItemAndRemainEditable(GameTestHelper h) {
        var first=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"owner"));
        var second=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"reader"));
        var book=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());
        CbcGcLabJournalItem.initialize(book,first);
        var original=CbcGcLabJournalItem.data(book);
        var journalId=original.getUUID("Id");
        var genome=UUID.randomUUID().toString();
        first.setItemInHand(InteractionHand.MAIN_HAND,book);
        h.assertTrue(CbcGcLabJournalItem.rename(first,InteractionHand.MAIN_HAND,journalId,genome,"синий-1"),"owner can name genome");
        second.setItemInHand(InteractionHand.MAIN_HAND,book);
        CbcGcLabJournalItem.initialize(book,second);
        h.assertTrue(CbcGcLabJournalItem.data(book).getUUID("Owner").equals(first.getUUID()),"first owner preserved");
        h.assertTrue(CbcGcLabJournalItem.rename(second,InteractionHand.MAIN_HAND,journalId,genome,"красный-два"),"another player may edit");
        h.assertTrue(CbcGcLabJournalItem.data(book).getCompound("Entries").getString(genome).equals("красный-два"),"entry stored on item");
        h.assertFalse(CbcGcLabJournalItem.rename(second,InteractionHand.MAIN_HAND,UUID.randomUUID(),genome,"forged"),"wrong journal id rejected");
        h.assertFalse(CbcGcLabJournalItem.rename(second,InteractionHand.MAIN_HAND,journalId,"not-a-uuid","forged"),"invalid genome rejected");
        var other=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());CbcGcLabJournalItem.initialize(other,second);
        h.assertTrue(CbcGcLabJournalItem.data(other).getCompound("Entries").isEmpty(),"different item has independent entries");
        h.succeed();
    }
}
