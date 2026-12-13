package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcBioProgressionGameTests {
    private record Fixture(CbcGcBioWorkbenchBlockEntity be, ServerPlayer player, CbcGcBioWorkbenchMenu menu) { }
    private static ItemStack module(String id,int level) {
        return CbcGcModuleItem.create(new CbcGcModuleData(id,level,ResourceLocation.withDefaultNamespace("cow"),false,1));
    }
    private static Fixture fixture(GameTestHelper h) {
        var pos = new BlockPos(4,1,4);
        h.setBlock(pos,CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be = (CbcGcBioWorkbenchBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"bio-progress"));
        player.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        var menu = new CbcGcBioWorkbenchMenu(1,player.getInventory(),be); player.containerMenu = menu;
        be.setItem(0,new ItemStack(CbcGcModItems.GENOME_DSDNA.get()));
        be.setItem(1,new ItemStack(CbcGcModItems.CAPSID_HELICAL.get()));
        be.setItem(2,new ItemStack(CbcGcModItems.ENVELOPE_NAKED.get()));
        be.setItem(3,new ItemStack(CbcGcModItems.SURFACE_CLASSIC.get()));
        be.setItem(8,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        CbcGcBioTubeGameTests.supplyArms(be);
        be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),12));
        be.setItem(10,new ItemStack(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get(),12));
        player.getInventory().setItem(9,module("cough",3));
        h.assertTrue(be.installModule(player,CbcGcPathogenModules.indexOf("cough")),"fixture transfers an actual item");
        return new Fixture(be,player,menu);
    }
    private static void complete(GameTestHelper h, CbcGcBioWorkbenchBlockEntity be) {
        be.setSpeed(256);
        for (int i=0;i<CbcGcBioWorkbenchBlockEntity.CRAFT_TICKS;i++)
            CbcGcBioWorkbenchBlockEntity.serverTick(h.getLevel(),be.getBlockPos(),be.getBlockState(),be);
    }
    private static void forceOutcome(GameTestHelper h,CbcGcBioWorkbenchBlockEntity be,boolean success,int mask) {
        var tag=be.saveWithoutMetadata(h.getLevel().registryAccess());
        tag.putBoolean("PlannedSuccess",success); tag.putInt("PlannedLossMask",mask);
        be.loadWithComponents(tag,h.getLevel().registryAccess());
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void assemblyChecklistUsesOnlyDesignatedSlots(GameTestHelper h) {
        var f=fixture(h);
        var amino=net.mcreator.cbcgc.menu.WorkbenchSupply.AMINO;
        var nucleotide=net.mcreator.cbcgc.menu.WorkbenchSupply.NUCLEOTIDE;
        f.be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),3));
        f.player.getInventory().setItem(10,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),32));
        h.assertTrue(f.menu.required(amino)==4 && f.menu.required(nucleotide)==1 && !f.menu.supplied(amino),
                "one module, fixed chassis cost, no inventory credit");
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"inventory is not a fallback payment source");
        h.assertTrue(f.player.getInventory().getItem(10).getCount()==32 && f.be.getItem(10).getCount()==12,
                "failed preflight leaves both inventory and bench intact");
        f.be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),4));
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+CbcGcPathogenModules.indexOf("fatigue"),module("fatigue",2));
        h.assertValueEqual(f.menu.required(nucleotide),2,"price follows physical count, not level");
        f.be.startCreate(f.player);
        h.assertTrue(f.be.isCrafting() && f.be.getItem(9).isEmpty() && f.be.getItem(10).getCount()==10,
                "exact displayed amount paid from both input slots");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oneModuleCanAssembleWithoutArtificialSecondModule(GameTestHelper h) {
        var f=fixture(h);
        h.assertTrue(f.menu.createConnected(f.player,new int[0]),"single installed module is allowed");
        h.assertTrue(f.be.isCrafting(),"single-module operation starts normally");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void sharedWorkspacePersistsInBlockEntityWithoutPersistingDragLocks(GameTestHelper h) {
        var f=fixture(h);
        f.be.tickWorkspace();
        int index=CbcGcPathogenModules.indexOf("cough");
        var workspace=f.be.workspace();
        h.assertTrue(workspace.begin(f.player.getUUID(),index,0),"owner grabs installed icon");
        h.assertTrue(workspace.move(f.player.getUUID(),index,530.25,220.5,0),"canonical position changes");
        String links=workspace.graph.saveState();
        var tag=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        f.be.loadWithComponents(tag,h.getLevel().registryAccess());
        h.assertTrue(Math.abs(f.be.workspace().x(index)-530.25)<.001,"workspace X restored from block NBT");
        h.assertTrue(Math.abs(f.be.workspace().y(index)-220.5)<.001,"workspace Y restored from block NBT");
        h.assertTrue(f.be.workspace().graph.saveState().equals(links),"topology and manual settings restored");
        h.assertFalse(f.be.workspace().busy(),"transient drag ownership is not persisted");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void sharedWorkspaceRejectsSecondViewerDragAndStaleMenuCommands(GameTestHelper h) {
        var f=fixture(h);
        int index=CbcGcPathogenModules.indexOf("cough");
        var other=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"workspace-other"));
        other.setPos(f.player.position());
        var otherMenu=new CbcGcBioWorkbenchMenu(2,other.getInventory(),f.be);other.containerMenu=otherMenu;
        f.menu.workspaceAction(f.player,new net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload(
                1,1,net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.BEGIN,index,0,0,0,0,0));
        otherMenu.workspaceAction(other,new net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload(
                2,1,net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.BEGIN,index,0,0,0,0,0));
        h.assertTrue(f.player.getUUID().equals(f.be.workspace().owner(index)),"second viewer cannot steal held module");
        double before=f.be.workspace().x(index);
        otherMenu.workspaceAction(other,new net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload(
                2,2,net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.MOVE,index,0,0,0,610,200));
        h.assertTrue(f.be.workspace().x(index)==before,"non-owner movement ignored");
        f.menu.removed(f.player);
        h.assertTrue(f.be.workspace().owner(index)==null,"closing menu releases lock");
        f.player.containerMenu=f.player.inventoryMenu;
        f.menu.workspaceAction(f.player,new net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload(
                1,3,net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.BEGIN,index,0,0,0,0,0));
        h.assertTrue(f.be.workspace().owner(index)==null,"stale menu cannot obtain another lock");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void sharedAssemblyUsesServerTopologyRatherThanInventedClientEdges(GameTestHelper h) {
        var f=fixture(h);
        int other=CbcGcPathogenModules.indexOf("fever");
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+other,module("fever",1));
        f.be.tickWorkspace();
        var workspace=f.be.workspace();
        for(var edge:workspace.graph.edges())workspace.disconnect(f.player.getUUID(),edge.a(),edge.slotA());
        int amino=f.be.getItem(9).getCount();
        h.assertFalse(f.menu.createShared(f.player),"server disconnected graph blocks live request");
        h.assertFalse(f.be.isCrafting(),"request does not start with disconnected server topology");
        h.assertValueEqual(f.be.getItem(9).getCount(),amino,"resources untouched");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void sharedWorkspacePlacesCarriedItemAtRequestedCanonicalPosition(GameTestHelper h) {
        var f=fixture(h);
        int index=CbcGcPathogenModules.indexOf("fever");
        f.menu.setCarried(module("fever",1));
        f.menu.workspaceAction(f.player,new net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload(
                1,1,net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.PLACE,index,0,0,0,520,180));
        h.assertTrue(f.menu.getCarried().isEmpty(),"physical item transferred from cursor");
        h.assertFalse(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index).isEmpty(),"item installed");
        h.assertTrue(Math.abs(f.be.workspace().x(index)-520)<.001,"drop location becomes shared X");
        h.assertTrue(Math.abs(f.be.workspace().y(index)-180)<.001,"drop location becomes shared Y");
        h.assertFalse(f.be.workspace().busy(),"placement leaves no drag lock");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void menuRequiresOneConnectedNetworkBeforeSpendingResources(GameTestHelper h) {
        var f=fixture(h);
        for(var id:new String[]{"fever","fatigue","nausea"})
            f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+CbcGcPathogenModules.indexOf(id),module(id,1));
        int cough=CbcGcPathogenModules.indexOf("cough"),fever=CbcGcPathogenModules.indexOf("fever");
        int fatigue=CbcGcPathogenModules.indexOf("fatigue"),nausea=CbcGcPathogenModules.indexOf("nausea");
        int amino=f.be.getItem(9).getCount(),nucleotide=f.be.getItem(10).getCount();
        h.assertFalse(f.menu.createConnected(f.player,new int[]{
                net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(cough,fever),
                net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(fatigue,nausea)}),"separate pairs rejected on server");
        h.assertFalse(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_CREATE),"old button cannot bypass network validation");
        h.assertFalse(f.be.isCrafting(),"invalid network never starts operation");
        h.assertValueEqual(f.be.getItem(9).getCount(),amino,"amino not spent");
        h.assertValueEqual(f.be.getItem(10).getCount(),nucleotide,"nucleotide not spent");
        h.assertTrue(f.menu.createConnected(f.player,new int[]{
                net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(cough,fever),
                net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(cough,fatigue),
                net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(cough,nausea)}),"single connected graph submitted");
        h.assertTrue(f.be.isCrafting(),"connected graph keeps normal assembly flow");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void connectionRequestUsesActualServerModulesAndActiveMenu(GameTestHelper h) {
        var f=fixture(h);int a=CbcGcPathogenModules.indexOf("cough"),b=CbcGcPathogenModules.indexOf("fever");
        int[] edge={net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(a,b)};
        h.assertFalse(f.menu.createConnected(f.player,edge),"cannot invent a module endpoint");
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+b,module("fever",1));
        f.player.containerMenu=new CbcGcBioWorkbenchMenu(2,f.player.getInventory(),f.be);
        h.assertFalse(f.menu.createConnected(f.player,edge),"stale menu cannot submit graph");
        h.assertFalse(f.be.isCrafting(),"rejected requests do not start an operation");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void adaptiveSlotsKeepMenuIndicesAndRestore(GameTestHelper h) {
        var f=fixture(h);
        var original=new java.util.ArrayList<>(f.menu.slots);
        var slotLayout=new net.mcreator.cbcgc.client.CbcGcBioWorkbenchSlotLayout(f.menu);
        for(var size:new int[][]{{320,240},{640,360},{960,540},{1920,1080},{427,240},{320,240}}) {
            var bounds=net.mcreator.cbcgc.client.ResponsiveLayoutEngine.calculate(size[0],size[1]);
            var layout=bounds.panels();
            slotLayout.apply(bounds,true);
            for(int i=0;i<f.menu.slots.size();i++) {
                var before=original.get(i);
                var after=f.menu.getSlot(i);
                h.assertValueEqual(after.index,before.index,"menu slot index stays stable");
                h.assertTrue(after.container==before.container,"slot container stays stable");
                h.assertValueEqual(after.getContainerSlot(),before.getContainerSlot(),"container slot stays stable");
                h.assertTrue(after.getItem()==before.getItem(),"synced stack remains the same");
                h.assertValueEqual(after.isActive(),before.isActive(),"slot activation remains unchanged");
            }
            var p=net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.playerSlot(layout,0);
            h.assertValueEqual(f.menu.getSlot(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE).x,p.x(),"inventory is repositioned");
            h.assertFalse(f.menu.getSlot(0).mayPlace(new ItemStack(Items.STONE)),"resizing keeps placement restrictions");
            h.assertFalse(f.menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST).isActive(),"module storage stays hidden");
        }
        var minimal=net.mcreator.cbcgc.client.ResponsiveLayoutEngine.calculate(320,240);
        slotLayout.apply(minimal,false);
        h.assertValueEqual(f.menu.getSlot(0).x,-10000,"secondary chassis slots are outside the hidden tab");
        var inventorySlot=f.menu.getSlot(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE);
        inventorySlot.set(new ItemStack(Items.STONE,7));
        slotLayout.apply(net.mcreator.cbcgc.client.ResponsiveLayoutEngine.calculate(1280,720),true);
        h.assertValueEqual(f.menu.getSlot(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE).getItem().getCount(),7,
                "inventory contents survive mode and tab changes");
        slotLayout.restore();
        for(int i=0;i<original.size();i++)
            h.assertTrue(f.menu.getSlot(i)==original.get(i),"original slot is restored");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void relocatedSlotKeepsStorageAndPlacementRules(GameTestHelper h) {
        var f=fixture(h);
        var original=f.menu.getSlot(0);
        var moved=new net.mcreator.cbcgc.client.CbcGcRelocatedSlot(original,50,60);
        var movedAgain=new net.mcreator.cbcgc.client.CbcGcRelocatedSlot(moved,70,80);
        h.assertValueEqual(movedAgain.index,original.index,"menu index remains unchanged");
        h.assertValueEqual(movedAgain.getContainerSlot(),original.getContainerSlot(),"container index remains unchanged");
        h.assertTrue(movedAgain.container==original.container,"slot uses original container");
        h.assertFalse(movedAgain.mayPlace(new ItemStack(Items.STONE)),"placement rules remain in effect");
        h.assertValueEqual(movedAgain.x,70,"new horizontal coordinate");
        h.assertValueEqual(movedAgain.y,80,"new vertical coordinate");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void workspaceCarriedTransferValidatesAndCannotDuplicate(GameTestHelper h) {
        var f=fixture(h);
        int index=CbcGcPathogenModules.indexOf("cough");
        int request=CbcGcBioWorkbenchMenu.BUTTON_CARRIED_MODULE_BASE+index;
        h.assertTrue(f.be.extractModule(f.player,index),"prepare empty workspace slot");
        f.menu.setCarried(new ItemStack(Items.STONE));
        h.assertFalse(f.menu.clickMenuButton(f.player,request),"non-module cursor rejected");
        h.assertValueEqual(f.menu.getCarried().getCount(),1,"rejected cursor remains intact");
        f.menu.setCarried(module("cough",3));
        int other=CbcGcPathogenModules.indexOf("fever");
        h.assertFalse(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_CARRIED_MODULE_BASE+other),
                "cursor type must match the requested module");
        var stale=new CbcGcBioWorkbenchMenu(2,f.player.getInventory(),f.be);
        h.assertFalse(stale.clickMenuButton(f.player,request),"a menu that is not open cannot install");
        h.assertValueEqual(f.menu.getCarried().getCount(),1,"stale request does not consume cursor");
        h.assertTrue(f.menu.clickMenuButton(f.player,request),"matching carried module installs");
        h.assertTrue(f.menu.getCarried().isEmpty(),"exactly the cursor item was consumed");
        h.assertFalse(f.menu.clickMenuButton(f.player,request),"replayed request cannot create a copy");
        h.assertTrue(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+index*2),
                "installed item can be returned");
        h.assertFalse(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+index*2),
                "replayed return cannot duplicate it");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalModuleTransfersNeverCreateLevelsOrDuplicateItems(GameTestHelper h) {
        var f=fixture(h); int index=CbcGcPathogenModules.indexOf("cough");
        h.assertFalse(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_MODULE_BASE+index*2+1),"legacy free level packets are rejected");
        h.assertValueEqual(f.be.getModuleLevel(index),3,"legacy request cannot alter physical level");
        h.assertTrue(f.player.getInventory().getItem(9).isEmpty(),"installation consumed the inventory item");
        h.assertFalse(f.be.installModule(f.player,index),"same module cannot be installed twice");
        h.assertTrue(f.be.extractModule(f.player,index),"extraction returns the installed item");
        h.assertFalse(f.be.extractModule(f.player,index),"replayed extraction cannot duplicate it");
        int count=0;
        for (var stack:f.player.getInventory().items) if (CbcGcModuleItem.data(stack)!=null) count+=stack.getCount();
        h.assertValueEqual(count,1,"exactly one physical item survives transfers");
        h.assertTrue(f.be.installModule(f.player,index),"returned module can be installed again");
        int[] leaked=f.be.getModules(); leaked[index]=5;
        h.assertValueEqual(f.be.getModuleLevel(index),3,"callers cannot mutate the cached levels");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void assemblyValidatesAllCostsBeforeSpendingAndLocksInputs(GameTestHelper h) {
        var f=fixture(h);
        var third=f.be.removeItem(7,1);
        f.be.setItem(7,f.be.getItem(5).copy());
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"wrong fluid inserted by old save/API cannot bypass server validation");
        f.be.setItem(7,ItemStack.EMPTY);
        f.be.startCreate(f.player);
        h.assertTrue(!f.be.isCrafting() && f.be.getItem(9).getCount()==12 && f.be.getItem(10).getCount()==12,
                "incomplete fluid payment does not spend either kit");
        f.be.setItem(7,third);
        h.assertTrue(f.menu.armReady(0) && f.menu.armReady(1) && f.menu.armReady(2),"other tubes still full");
        f.be.setItem(10,ItemStack.EMPTY);
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"missing nucleotide rejects start");
        h.assertValueEqual(f.be.getItem(9).getCount(),12,"failed preflight spends no amino kits");
        f.be.setItem(10,new ItemStack(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get(),12));
        f.be.startCreate(f.player);
        h.assertTrue(f.be.isCrafting(),"valid physical batch starts");
        h.assertValueEqual(f.be.getItem(9).getCount(),8,"amino unit cost paid once");
        h.assertValueEqual(f.be.getItem(10).getCount(),11,"nucleotide cost counts installed modules");
        f.be.startCreate(f.player);
        h.assertValueEqual(f.be.getItem(9).getCount(),8,"repeated start does not double charge");
        h.assertTrue(f.be.removeItem(0,1).isEmpty(),"container extraction is locked");
        f.be.setItem(0,ItemStack.EMPTY);
        h.assertFalse(f.be.getItem(0).isEmpty(),"container replacement is locked");
        h.assertFalse(f.menu.getSlot(0).mayPickup(f.player),"chassis slot extraction is locked");
        h.assertFalse(f.menu.getSlot(0).mayPlace(new ItemStack(CbcGcModItems.GENOME_DSDNA.get())),"chassis slot insertion is locked");
        h.assertFalse(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_CLEAR),"clear request cannot interrupt active batch");
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        f.be.loadWithComponents(saved,h.getLevel().registryAccess());
        h.assertTrue(f.be.isCrafting(),"operation survives reload");
        h.assertTrue(f.be.paidArmType()==f.be.getPathogenType(),"paid pour survives reload");
        for(int slot=5;slot<8;slot++)h.assertTrue(f.be.getItem(slot).is(CbcGcModItems.TEST_TUBE)
                && net.mcreator.cbcgc.item.CbcGcTestTubeItem.fluid(f.be.getItem(slot)).isEmpty(),"fluid spent, actual glass retained");
        var restored=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(saved.getBoolean("PlannedSuccess")==restored.getBoolean("PlannedSuccess")
                && saved.getInt("PlannedLossMask")==restored.getInt("PlannedLossMask")
                && saved.getString("PlannedStrain").equals(restored.getString("PlannedStrain")),"reload cannot reroll outcome or identity");
        complete(h,f.be);
        h.assertValueEqual(f.be.getItem(9).getCount(),8,"completion never charges twice");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void successfulPhysicalAssemblyConsumesInputsAndPreservesConfiguration(GameTestHelper h) {
        var f=fixture(h); f.be.startCreate(f.player); forceOutcome(h,f.be,true,0); complete(h,f.be);
        var output=f.be.getItem(4);
        h.assertTrue(output.is(CbcGcModItems.TEST_TUBE.get()),"result uses existing tube item");
        h.assertTrue(output.get(CbcGcModDataComponents.PATHOGEN_CONFIG.get()).contains("cough:3"),"result saves actual physical level");
        h.assertTrue(output.has(CbcGcModDataComponents.STRAIN_ID.get()),"result has strain identity");
        for (int i=0;i<4;i++) h.assertTrue(f.be.getItem(i).isEmpty(),"success consumes all chassis components including genome");
        for (int i=CbcGcBioWorkbenchBlockEntity.MODULE_FIRST;i<f.be.getContainerSize();i++)
            h.assertTrue(f.be.getItem(i).isEmpty(),"success consumes installed physical modules");
        h.assertTrue(f.be.getItem(8).isEmpty(),"tube transferred to output once");
        var taken=f.be.removeItem(4,1); complete(h,f.be);
        h.assertTrue(f.be.getItem(4).isEmpty() && !taken.isEmpty(),"taking output cannot recreate completed batch");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void failureAppliesIndependentSavedLossesAndReturnsTube(GameTestHelper h) {
        var f=fixture(h); int index=CbcGcPathogenModules.indexOf("cough");
        f.be.startCreate(f.player);
        // A selected loss mask tests application independently of RNG: genome lost, capsid/envelope/surface kept.
        forceOutcome(h,f.be,false,1|(1<<(4+index))); complete(h,f.be);
        h.assertTrue(f.be.getItem(0).isEmpty(),"genome is a chassis loss");
        for(int i=1;i<4;i++) h.assertFalse(f.be.getItem(i).isEmpty(),"unselected chassis item survives");
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index).isEmpty(),"selected module lost");
        h.assertTrue(f.be.getItem(8).is(CbcGcModItems.TEST_TUBE.get()) && f.be.getItem(4).isEmpty(),"failure keeps empty tube and produces no strain");
        h.assertValueEqual(f.be.getItem(9).getCount(),8,"reserve kits are untouched after start");
        for(int slot=5;slot<8;slot++)h.assertTrue(f.be.getItem(slot).is(CbcGcModItems.TEST_TUBE)
                && net.mcreator.cbcgc.item.CbcGcTestTubeItem.fluid(f.be.getItem(slot)).isEmpty(),"failure cannot refund consumed liquid");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void qualityChangesLossesButNeverAssemblyChance(GameTestHelper h) {
        var f=fixture(h); int chance=f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE);
        f.be.setItem(9,new ItemStack(CbcGcModItems.PRECISION_AMINO_ACID_KIT.get(),12));
        f.be.setItem(10,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),12));
        h.assertValueEqual(f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE),chance,"quality provides no success bonus");
        h.assertValueEqual(CbcGcBioQuality.BASIC.lossPercent(),100,"basic loss probability");
        h.assertValueEqual(CbcGcBioQuality.PURIFIED.lossPercent(),50,"purified loss probability");
        h.assertValueEqual(CbcGcBioQuality.PRECISION.lossPercent(),20,"precision loss probability");
        var random=net.minecraft.util.RandomSource.create(42);
        int purified=0,precision=0;
        for(int i=0;i<10000;i++) {
            h.assertTrue(CbcGcBioQuality.BASIC.loses(random),"basic always loses on failure");
            if(CbcGcBioQuality.PURIFIED.loses(random)) purified++;
            if(CbcGcBioQuality.PRECISION.loses(random)) precision++;
        }
        h.assertTrue(purified>4750 && purified<5250 && precision>1750 && precision<2250,"seeded independent loss rolls follow quality table");
        f.be.startCreate(f.player);
        var tag=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        int index=CbcGcPathogenModules.indexOf("cough");
        if(!tag.getBoolean("PlannedSuccess")) h.assertTrue((tag.getInt("PlannedLossMask")&(1<<(4+index)))!=0,"basic nucleotides always lose module after failed batch");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void moduleUpgradeHasSavedSuccessLossAndSurvivalBranches(GameTestHelper h) {
        var f=fixture(h); int index=CbcGcPathogenModules.indexOf("cough"),slot=CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index;
        h.assertTrue(CbcGcBioQuality.upgradeChance(1)==90 && CbcGcBioQuality.upgradeChance(2)==70
                && CbcGcBioQuality.upgradeChance(3)==50 && CbcGcBioQuality.upgradeChance(4)==30,"approved upgrade chances");
        f.be.startUpgrade(f.player,index);
        h.assertValueEqual(f.be.getItem(10).getCount(),9,"level III provisional cost is three kits");
        f.be.startUpgrade(f.player,index);
        h.assertValueEqual(f.be.getItem(10).getCount(),9,"repeated request cannot pay twice");
        forceOutcome(h,f.be,true,0); complete(h,f.be);
        h.assertValueEqual(CbcGcModuleItem.data(f.be.getItem(slot)).level(),4,"success increments one physical level");
        f.be.startUpgrade(f.player,index); forceOutcome(h,f.be,false,0); complete(h,f.be);
        h.assertValueEqual(CbcGcModuleItem.data(f.be.getItem(slot)).level(),4,"failed surviving module retains level");
        f.be.setItem(10,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),8));
        f.be.startUpgrade(f.player,index); forceOutcome(h,f.be,false,1); complete(h,f.be);
        h.assertTrue(f.be.getItem(slot).isEmpty(),"failed lost module is consumed");
        f.be.setItem(slot,module("cough",5)); f.be.startUpgrade(f.player,index);
        h.assertFalse(f.be.isCrafting(),"level V cannot be upgraded");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void malformedModulesAndLegacyVirtualLevelsCannotCreateResources(GameTestHelper h) {
        var f=fixture(h); int index=CbcGcPathogenModules.indexOf("cough"),slot=CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index;
        for (var invalid:java.util.List.of(
                new CbcGcModuleData("unknown",1,ResourceLocation.withDefaultNamespace("cow"),false,1),
                new CbcGcModuleData("cough",6,ResourceLocation.withDefaultNamespace("cow"),false,1),
                new CbcGcModuleData("cough",1,ResourceLocation.withDefaultNamespace("player"),false,1),
                new CbcGcModuleData("cough",1,ResourceLocation.withDefaultNamespace("cow"),true,1),
                new CbcGcModuleData("cough",1,ResourceLocation.withDefaultNamespace("cow"),false,2))) {
            h.assertFalse(invalid.valid(),"server rejects invalid catalogue/version/source/level/unique data");
        }
        f.be.setItem(slot,ItemStack.EMPTY);
        var tag=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        tag.remove("PhysicalBioVersion"); tag.putIntArray("Modules",new int[]{5,5,5,5,5,5});
        tag.putInt("CraftProgress",1); tag.putInt("CraftTotal",200);
        f.be.loadWithComponents(tag,h.getLevel().registryAccess());
        h.assertFalse(f.be.isCrafting(),"legacy virtual operation is not resumed");
        h.assertValueEqual(f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_MODULE_COUNT),0,"virtual levels do not manufacture physical modules");
        h.assertFalse(f.be.getItem(0).isEmpty(),"legacy real chassis item is preserved");
        h.assertValueEqual(f.be.getItem(9).getCount(),12,"real kit items survive loading");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalModuleDataSurvivesSaveAndNetworkRoundTrip(GameTestHelper h) {
        var data=new CbcGcModuleData("blindness",5,ResourceLocation.withDefaultNamespace("enderman"),false,1);
        var stack=CbcGcModuleItem.create(data);
        var saved=stack.save(h.getLevel().registryAccess());
        var restored=ItemStack.parseOptional(h.getLevel().registryAccess(),(net.minecraft.nbt.CompoundTag)saved);
        h.assertTrue(data.equals(CbcGcModuleItem.data(restored)),"item save preserves all immutable fields");
        var buffer=io.netty.buffer.Unpooled.buffer();
        try {
            CbcGcModuleData.STREAM_CODEC.encode(buffer,data);
            h.assertTrue(data.equals(CbcGcModuleData.STREAM_CODEC.decode(buffer)),"network roundtrip preserves identity, level and origin");
        } finally { buffer.release(); }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void impossibleAssembliesRejectWithoutSpendingKits(GameTestHelper h) {
        var f=fixture(h);
        f.be.setItem(1,new ItemStack(CbcGcModItems.CAPSID_ICOSAHEDRAL.get()));
        for(int i=0;i<6;i++) f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i,module(CbcGcPathogenModules.MVP.get(i).id(),1));
        h.assertValueEqual(f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE),0,"icosahedral hard limit cannot be bought through quality");
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"hard-limit batch rejected");
        h.assertValueEqual(f.be.getItem(9).getCount(),12,"hard-limit rejection is free");
        f.be.setItem(1,new ItemStack(CbcGcModItems.CAPSID_HELICAL.get()));
        for(int i=0;i<CbcGcPathogenModules.MVP.size();i++)
            f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i,module(CbcGcPathogenModules.MVP.get(i).id(),5));
        h.assertValueEqual(f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE),0,"penalties at or above 100 prohibit crafting instead of a free 1-percent chance");
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"zero-chance batch rejected");
        h.assertValueEqual(f.be.getItem(10).getCount(),12,"invalid assembly spends no nucleotides");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void concurrentMenusCannotAlterAnActivePhysicalOperation(GameTestHelper h) {
        var f=fixture(h);
        var second=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"bio-second"));
        second.setPos(f.player.position());
        var menu2=new CbcGcBioWorkbenchMenu(2,second.getInventory(),f.be); second.containerMenu=menu2;
        f.be.startCreate(f.player);
        int index=CbcGcPathogenModules.indexOf("cough");
        h.assertFalse(menu2.clickMenuButton(second,CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+index*2),"second viewer cannot extract during operation");
        h.assertFalse(menu2.clickMenuButton(second,CbcGcBioWorkbenchMenu.BUTTON_UPGRADE_BASE+index),"second viewer cannot replace active operation");
        h.assertFalse(menu2.getSlot(0).mayPickup(second),"shared slot locks apply to every viewer");
        f.be.startCreate(second);
        h.assertValueEqual(f.be.getItem(9).getCount(),8,"second start does not spend resources again");
        second.setPos(second.position().add(100,0,0));
        complete(h,f.be);
        h.assertFalse(menu2.clickMenuButton(second,CbcGcBioWorkbenchMenu.BUTTON_CLEAR),"out-of-range stale menu request rejected");
        h.succeed();
    }
}
