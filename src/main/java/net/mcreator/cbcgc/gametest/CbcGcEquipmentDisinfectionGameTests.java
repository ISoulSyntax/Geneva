package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcEquipmentDisinfectionGameTests {
    private static CbcGcBioTrace trace(int resistance) {
        return new CbcGcBioTrace(UUID.randomUUID(),"chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=blood_transmission:5"
                +(resistance>0?",antiseptic_resistance:"+resistance:""),Long.MAX_VALUE);
    }
    private static ServerPlayer player(GameTestHelper h) {
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"equipment-treat"));
        var pos=h.absolutePos(new BlockPos(2,2,2));p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);return p;
    }
    private static ItemStack equipment(boolean tube,CbcGcBioTrace... traces) {
        var item=new ItemStack(tube?CbcGcModItems.TEST_TUBE.get():CbcGcModItems.SYRINGE.get());
        if(traces.length>0)item.set(tube?CbcGcModDataComponents.TUBE_RESIDUE:CbcGcModDataComponents.DIRTY_NEEDLE,List.of(traces));return item;
    }
    private static List<CbcGcBioTrace> residue(ItemStack item) {
        return item.is(CbcGcModItems.TEST_TUBE)?CbcGcTubePathogens.residue(item):CbcGcSyringePathogens.needle(item);
    }
    private static List<Component> tooltip(ItemStack item,boolean advanced) {
        var lines=new ArrayList<Component>();item.getItem().appendHoverText(item,Item.TooltipContext.EMPTY,lines,advanced?TooltipFlag.ADVANCED:TooltipFlag.NORMAL);return lines;
    }
    private static int countInventory(ServerPlayer p,Component name) {
        int count=0;for(int i=0;i<p.getInventory().getContainerSize();i++) {
            var item=p.getInventory().getItem(i);if(CbcGcEquipmentStacks.equipment(item) && item.getHoverName().equals(name))count+=item.getCount();
        }return count;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void exactSurvivalBoundariesAtEveryLevelAndNoResistanceAlwaysRemoved(GameTestHelper h) {
        long now=System.currentTimeMillis();
        h.assertTrue(CbcGcEquipmentDisinfection.survivors(List.of(trace(0)),now,()->0).isEmpty(),"no module cannot survive even zero roll");
        for(int level=1;level<=5;level++) {
            var trace=trace(level);double chance=.02*level;
            h.assertTrue(CbcGcEquipmentDisinfection.survivors(List.of(trace),now,()->Math.nextDown(chance)).equals(List.of(trace)),"below boundary survives at level "+level);
            h.assertTrue(CbcGcEquipmentDisinfection.survivors(List.of(trace),now,()->chance).isEmpty(),"at boundary removed at level "+level);
        }
        var expired=new CbcGcBioTrace(UUID.randomUUID(),trace(5).config(),now-1);
        h.assertTrue(CbcGcEquipmentDisinfection.survivors(List.of(expired),now,()->0).isEmpty(),"expired trace cannot be revived by cleaning");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void eachDistinctStrainGetsOneIndependentRollWithoutResettingIdentityOrExpiry(GameTestHelper h) {
        var a=trace(1);var b=trace(5);var c=trace(3);var calls=new java.util.concurrent.atomic.AtomicInteger();
        var result=CbcGcEquipmentDisinfection.survivors(List.of(a,a,b,c),System.currentTimeMillis(),()->new double[]{.01,.5,.02}[calls.getAndIncrement()]);
        h.assertTrue(result.equals(List.of(a,c)),"only independently surviving strains retained unchanged");h.assertValueEqual(calls.get(),3,"same strain is not rolled twice");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void actualTreatmentCostsOneBottleForCleanDirtyAndResistantEquipmentInEitherHand(GameTestHelper h) {
        var antiseptic=(CbcGcEquipmentAntisepticItem)CbcGcModItems.EQUIPMENT_ANTISEPTIC.get();
        long seed=0;while(net.minecraft.util.RandomSource.create(seed).nextDouble()>=.1)seed++;
        for(boolean tube:new boolean[]{false,true})for(var hand:InteractionHand.values())for(int resistance:new int[]{-1,0,5}) {
            var p=player(h);var item=resistance<0?equipment(tube):equipment(tube,trace(resistance));
            var other=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
            p.setItemInHand(hand,new ItemStack(CbcGcModItems.EQUIPMENT_ANTISEPTIC.get()));p.setItemInHand(other,item);p.getRandom().setSeed(seed);
            h.assertTrue(antiseptic.use(h.getLevel(),p,hand).getResult().consumesAction(),"same accepted action for clean, fully cleaned or surviving contamination");
            h.assertTrue(p.getItemInHand(hand).is(Items.GLASS_BOTTLE),"exactly one antiseptic consumed with one bottle returned");
            h.assertTrue(residue(item).isEmpty()==(resistance!=5),"real server RNG follows resistance, without changing public action result");
            h.assertValueEqual(item.getMaxStackSize(),1,"stack limit cannot reveal treatment outcome");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fullContainersAreRejectedWithoutTreatingContentsOrChargingConsumable(GameTestHelper h) {
        for(boolean tube:new boolean[]{false,true}) {
            var p=player(h);var item=equipment(tube,trace(5));item.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("cow"),UUID.randomUUID(),"donor",0xA03030,1));
            p.setItemInHand(InteractionHand.OFF_HAND,item);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.EQUIPMENT_ANTISEPTIC.get()));var before=item.copy();
            h.assertTrue(((CbcGcEquipmentAntisepticItem)CbcGcModItems.EQUIPMENT_ANTISEPTIC.get()).use(h.getLevel(),p,InteractionHand.MAIN_HAND).getResult()==InteractionResult.FAIL,"full equipment cannot be treated");
            h.assertTrue(ItemStack.isSameItemSameComponents(before,item) && p.getMainHandItem().is(CbcGcModItems.EQUIPMENT_ANTISEPTIC),"rejection preserves specimen, residue and reagent");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanDirtyAndTreatedEquipmentHaveIdenticalNamesTooltipsAndStacking(GameTestHelper h) {
        for(boolean tube:new boolean[]{false,true}) {
            var clean=equipment(tube);var dirty=equipment(tube,trace(5));var treated=dirty.copy();
            CbcGcEquipmentDisinfection.treat(treated,System.currentTimeMillis(),()->0);
            for(var item:List.of(clean,dirty,treated)) {
                item.set(DataComponents.MAX_STACK_SIZE,16); // Even an old saved override must not reveal cleanliness.
                h.assertValueEqual(item.getMaxStackSize(),1,"unconditional item-level limit");h.assertFalse(item.isStackable(),"all equipment single");
                h.assertTrue(item.getHoverName().equals(clean.getHoverName()),"residue does not rename equipment");
                for(boolean advanced:new boolean[]{false,true})h.assertTrue(tooltip(item,advanced).equals(tooltip(clean,advanced)),"no conditional dirty or survived warnings in item tooltip");
            }
            h.assertFalse(ItemEntity.areMergable(clean,clean.copy()),"even equal clean equipment does not merge on ground");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void survivingNeedleCanStillTransmitOnNextBloodDraw(GameTestHelper h) {
        var p=player(h);var trace=trace(5);var item=equipment(false,trace);
        CbcGcEquipmentDisinfection.treat(item,System.currentTimeMillis(),()->0);
        var donor=h.spawn(net.minecraft.world.entity.EntityType.COW,3,2,2);donor.getRandom().setSeed(0);
        CbcGcSyringePathogens.draw(p,donor,item,System.currentTimeMillis());
        h.assertTrue(CbcGcTransmission.has(donor,trace.strain(),System.currentTimeMillis()),"survival is functional dirty-needle contamination, not cosmetic data");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void survivingTubeResidueEntersNextActualBloodSample(GameTestHelper h) {
        var p=player(h);var trace=trace(5);var tube=equipment(true,trace);CbcGcEquipmentDisinfection.treat(tube,System.currentTimeMillis(),()->0);
        var syringe=equipment(false);syringe.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("cow"),UUID.randomUUID(),"fresh donor",0xA03030,1));
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe);p.setItemInHand(InteractionHand.OFF_HAND,tube);
        h.assertTrue(CbcGcSyringePathogens.pourIntoTube(p,InteractionHand.MAIN_HAND),"normal transfer still works after treatment");
        h.assertTrue(CbcGcTubePathogens.contents(p.getOffhandItem()).equals(List.of(trace)),"resistant residue contaminates next contents");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyPlayerStacksAndCursorAreSplitWithoutLosingMetadataOrCreatingCopies(GameTestHelper h) {
        var p=player(h);var name=Component.literal(UUID.randomUUID().toString());var old=equipment(false,trace(5));old.set(DataComponents.CUSTOM_NAME,name);old.set(DataComponents.MAX_STACK_SIZE,16);old.setCount(4);
        p.setItemInHand(InteractionHand.MAIN_HAND,old);p.setItemInHand(InteractionHand.OFF_HAND,old.copyWithCount(3));p.containerMenu.setCarried(old.copyWithCount(2));
        var expected=old.copyWithCount(1);expected.set(DataComponents.MAX_STACK_SIZE,1);
        CbcGcEquipmentStacks.normalizePlayer(p);CbcGcEquipmentStacks.normalizePlayer(p);
        h.assertValueEqual(countInventory(p,name)+p.containerMenu.getCarried().getCount(),9,"four main + three offhand + two cursor remain nine real items");
        for(int n=0;n<p.getInventory().getContainerSize();n++) {
            var item=p.getInventory().getItem(n);if(CbcGcEquipmentStacks.equipment(item))h.assertTrue(item.getCount()==1 && ItemStack.isSameItemSameComponents(item,expected),"each migrated item keeps provenance/residue/name");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void fullInventoryMigrationDropsOnlyTheSurplusAsIndividualEquipment(GameTestHelper h) {
        var p=player(h);for(int n=0;n<36;n++)p.getInventory().setItem(n,new ItemStack(Items.STONE,64));
        var name=Component.literal(UUID.randomUUID().toString());var old=equipment(true);old.set(DataComponents.CUSTOM_NAME,name);old.setCount(16);p.setItemInHand(InteractionHand.MAIN_HAND,old);
        CbcGcEquipmentStacks.normalizePlayer(p);CbcGcEquipmentStacks.normalizePlayer(p);int dropped=0;
        for(var entity:h.getLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(4)))if(entity.getItem().getHoverName().equals(name)) {
            h.assertValueEqual(entity.getItem().getCount(),1,"surplus dropped in singles");dropped++;
        }
        h.assertValueEqual(dropped,15,"no space: exactly fifteen extra units dropped once");h.assertValueEqual(countInventory(p,name),1,"original one remains in hand");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oldChestStacksAreSpreadAcrossSlotsWithoutTreatingOrRevealingThem(GameTestHelper h) {
        var p=player(h);var chest=new SimpleContainer(27);var old=equipment(true,trace(5));chest.setItem(0,old);old.setCount(16); // Simulate raw legacy NBT, not a new insertion clamped to one.
        var menu=ChestMenu.threeRows(1,p.getInventory(),chest);CbcGcEquipmentStacks.normalizeMenu(menu,p);CbcGcEquipmentStacks.normalizeMenu(menu,p);
        int count=0;for(int n=0;n<27;n++)if(!chest.getItem(n).isEmpty()) {
            h.assertValueEqual(chest.getItem(n).getCount(),1,"legacy chest slots contain individual tubes");h.assertTrue(residue(chest.getItem(n)).equals(residue(old)),"migration neither cleans nor infects");count++;
        }
        h.assertValueEqual(count,16,"all original tubes retained in existing container");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oldDroppedStackSplitsWithUniqueEntityIdsAndPreservedPickupDelay(GameTestHelper h) {
        var name=Component.literal(UUID.randomUUID().toString());var old=equipment(false,trace(5));old.setCount(5);old.set(DataComponents.CUSTOM_NAME,name);
        var pos=h.absoluteVec(new net.minecraft.world.phys.Vec3(2,4,2));var entity=new ItemEntity(h.getLevel(),pos.x,pos.y,pos.z,old);entity.setPickUpDelay(77);h.getLevel().addFreshEntity(entity);
        var ids=new HashSet<UUID>();for(var item:h.getLevel().getEntitiesOfClass(ItemEntity.class,entity.getBoundingBox().inflate(3)))if(item.getItem().getHoverName().equals(name)) {
            h.assertValueEqual(item.getItem().getCount(),1,"each world item is single");h.assertTrue(item.hasPickUpDelay() && residue(item.getItem()).equals(residue(old)),"pickup delay and contamination retained");ids.add(item.getUUID());
        }
        h.assertValueEqual(ids.size(),5,"five entities with fresh non-colliding UUIDs");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void biosynthesisAcceptsEmptyUsedTubeAndPreservesHiddenResidueInItsOutput(GameTestHelper h) {
        var p=player(h);var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be=(CbcGcBioWorkbenchBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));p.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        be.setItem(0,new ItemStack(CbcGcModItems.GENOME_DSDNA.get()));be.setItem(1,new ItemStack(CbcGcModItems.CAPSID_BRICK.get()));be.setItem(2,new ItemStack(CbcGcModItems.ENVELOPE_NAKED.get()));be.setItem(3,new ItemStack(CbcGcModItems.SURFACE_CLASSIC.get()));
        var trace=trace(5);var tube=equipment(true,trace);be.setItem(8,tube);be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),16));be.setItem(10,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),16));
        CbcGcBioTubeGameTests.supplyArms(be);
        be.setItem(11+CbcGcPathogenModules.indexOf("cough"),CbcGcModuleItem.create(new CbcGcModuleData("cough",1,ResourceLocation.withDefaultNamespace("cow"),false,1)));
        var menu=new CbcGcBioWorkbenchMenu(1,p.getInventory(),be);h.assertTrue(menu.getSlot(8).mayPlace(tube),"empty used tube is not rejected as a hidden cleanliness test");be.startCreate(p);
        h.assertTrue(be.isCrafting(),"server also accepts it without exposing residue");var saved=be.saveWithoutMetadata(h.getLevel().registryAccess());saved.putBoolean("PlannedSuccess",true);be.loadWithComponents(saved,h.getLevel().registryAccess());be.setSpeed(256);
        for(int n=0;n<200;n++)CbcGcBioWorkbenchBlockEntity.serverTick(h.getLevel(),be.getBlockPos(),be.getBlockState(),be);
        h.assertTrue(CbcGcTubePathogens.residue(be.getItem(4)).equals(List.of(trace)) && CbcGcTubePathogens.contents(be.getItem(4)).size()==2,"synthesis does not secretly sterilize original vessel");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void twoTubeRecipeStillDeliversTwoIndividualItemsAndSurvivesRecipeNetworkCodec(GameTestHelper h) {
        var recipe=h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","test_tube")).orElseThrow().value();
        h.assertTrue(recipe instanceof CbcGcTestTubeRecipe,"registered batch recipe accepts two non-stackable outputs without changing material yield");
        var result=recipe.getResultItem(h.getLevel().registryAccess()).copy();h.assertValueEqual(result.getCount(),2,"original two-tube yield retained");
        var p=player(h);p.getInventory().add(result);CbcGcEquipmentStacks.normalizePlayer(p);int count=0;
        for(var item:p.getInventory().items)if(item.is(CbcGcModItems.TEST_TUBE)) {h.assertValueEqual(item.getCount(),1,"crafting batch splits into individual inventory entries");count++;}
        h.assertValueEqual(count,2,"no lost or extra crafted tube");
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),h.getLevel().registryAccess());
        try {
            var serializer=new CbcGcTestTubeRecipe.Serializer();serializer.streamCodec().encode(buf,(CbcGcTestTubeRecipe)recipe);var decoded=serializer.streamCodec().decode(buf);
            h.assertValueEqual(decoded.getResultItem(h.getLevel().registryAccess()).getCount(),2,"client recipe sync retains batch size");
        }finally {buf.release();}h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void realCraftingShiftClickConsumesFiveGlassAndDeliversExactlyTwoWithoutMigratingPreview(GameTestHelper h) {
        var p=player(h);var pos=new BlockPos(4,1,4);h.setBlock(pos,net.minecraft.world.level.block.Blocks.CRAFTING_TABLE);
        var menu=new net.minecraft.world.inventory.CraftingMenu(1,p.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(),h.absolutePos(pos)));p.containerMenu=menu;
        for(int slot:new int[]{1,3,4,6,8})menu.getSlot(slot).set(new ItemStack(Items.GLASS));
        h.assertTrue(menu.getSlot(0).getItem().is(CbcGcModItems.TEST_TUBE) && menu.getSlot(0).getItem().getCount()==2,"real crafting grid finds the original two-unit recipe");
        CbcGcEquipmentStacks.normalizeMenu(menu,p);int before=0;for(var item:p.getInventory().items)if(item.is(CbcGcModItems.TEST_TUBE))before+=item.getCount();
        h.assertValueEqual(before,0,"migration must never manufacture items from result preview");
        menu.quickMoveStack(p,0);CbcGcEquipmentStacks.normalizePlayer(p);int result=0;
        for(var item:p.getInventory().items)if(item.is(CbcGcModItems.TEST_TUBE)) {h.assertValueEqual(item.getCount(),1,"real shift-click output stored singly");result+=item.getCount();}
        h.assertValueEqual(result,2,"exactly two real crafted tubes, no loss or duplicate preview");
        for(int slot:new int[]{1,3,4,6,8})h.assertTrue(menu.getSlot(slot).getItem().isEmpty(),"original glass cost consumed exactly once");h.succeed();
    }
}
