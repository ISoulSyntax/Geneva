package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.create.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcFilterBasinGameTests {
    private static final BlockPos POS=new BlockPos(4,2,4);
    private static CbcGcFilterBasinBlockEntity fixture(GameTestHelper h) {
        h.setBlock(POS,CbcGcModBlocks.FILTER_BASIN.get().defaultBlockState());
        return (CbcGcFilterBasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(POS));
    }
    private static CbcGcFilteringRecipe recipe(GameTestHelper h,String name) {
        return (CbcGcFilteringRecipe)h.getLevel().getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath("cbc_gc","filtration/"+name)).orElseThrow().value();
    }
    private static void supply(CbcGcFilterBasinBlockEntity basin) {
        basin.inputItems.setStackInSlot(0,new ItemStack(CbcGcFoundationMaterials.item("laboratory_filter")));
        basin.fluidHandler().fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);
    }
    private static int spent(CbcGcFilterBasinBlockEntity basin) {
        int count=0;
        for(int i=0;i<9;i++)if(basin.outputItems.getStackInSlot(i).is(CbcGcModItems.SPENT_LABORATORY_FILTER.get()))
            count+=basin.outputItems.getStackInSlot(i).getCount();
        return count;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oneBasinFiltersWaterAsFluidWithoutAnyBottles(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        var recipe=recipe(h,"water_filtering");
        h.assertTrue(recipe.apply(basin,true),"complete batch can fit");
        h.assertValueEqual(basin.input.getFluidAmount(),1000,"simulation consumes nothing");
        h.assertTrue(recipe.apply(basin,false),"batch applied once");
        h.assertTrue(basin.output.getFluid().is(CbcGcModFluids.FILTERED_WATER.get()),"real registered fluid");
        h.assertValueEqual(basin.output.getFluidAmount(),1000,"equal volume");
        h.assertValueEqual(basin.input.getFluidAmount(),0,"raw water consumed");
        h.assertValueEqual(spent(basin),0,"cartridge is not exhausted after one batch");
        h.assertValueEqual(CbcGcFilterCartridge.remaining(basin.installedFilter()),2,"two uses remain");
        h.assertFalse(recipe.apply(basin,false),"no free repeat");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void insufficientInputOrBlockedOutputCannotLoseWaterOrCartridge(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        var recipe=recipe(h,"water_filtering");
        basin.input.drain(1,FluidAction.EXECUTE);
        h.assertFalse(recipe.apply(basin,false),"999 mB is insufficient");
        basin.input.fill(new FluidStack(Fluids.WATER,1),FluidAction.EXECUTE);
        basin.output.fill(new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),4000),FluidAction.EXECUTE);
        h.assertFalse(recipe.apply(basin,false),"full output prevents debit");
        h.assertValueEqual(basin.input.getFluidAmount(),1000,"input retained");
        h.assertFalse(basin.inputItems.getStackInSlot(0).isEmpty(),"cartridge retained");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void outputPipesNeverDrainUnfilteredInput(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        h.assertTrue(basin.fluidHandler().drain(1000,FluidAction.EXECUTE).isEmpty(),"outlet cannot steal raw water");
        h.assertTrue(recipe(h,"water_filtering").apply(basin,false),"processing");
        var drained=basin.fluidHandler().drain(1000,FluidAction.EXECUTE);
        h.assertTrue(drained.is(CbcGcModFluids.FILTERED_WATER.get()),"pipe carries filtered identity");
        h.assertValueEqual(drained.getAmount(),1000,"pipe volume");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void bucketTubeAndBottleUseTheSameRegisteredFluid(GameTestHelper h) {
        var basin=fixture(h);
        basin.output.fill(new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),2000),FluidAction.EXECUTE);
        var bucket=FluidUtil.tryFillContainer(new ItemStack(Items.BUCKET),basin.fluidHandler(),1000,null,true);
        h.assertTrue(bucket.isSuccess() && bucket.getResult().is(CbcGcModItems.FILTERED_WATER_BUCKET.get()),"bucket preserves fluid");
        var tube=FluidUtil.tryFillContainer(new ItemStack(CbcGcModItems.TEST_TUBE.get()),basin.fluidHandler(),250,null,true);
        h.assertTrue(tube.isSuccess(),"tube can fill");
        h.assertTrue(CbcGcTestTubeItem.fluid(tube.getResult()).is(CbcGcModFluids.FILTERED_WATER.get()),"same identity in tube");
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE));
        var hit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(POS)),Direction.UP,h.absolutePos(POS),false);
        basin.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(player.getMainHandItem().is(CbcGcModItems.FILTERED_WATER_BOTTLE.get()),"manual bottle fills");
        h.assertValueEqual(basin.output.getFluidAmount(),500,"1000+250+250 withdrawn");
        var handler=CbcGcFilteredWaterBottleItem.handler(player.getMainHandItem());
        h.assertTrue(handler.drain(249,FluidAction.EXECUTE).isEmpty(),"bottle cannot partially vanish");
        h.assertTrue(handler.drain(250,FluidAction.EXECUTE).is(CbcGcModFluids.FILTERED_WATER.get()),"bottle fluid capability");
        h.assertTrue(handler.getContainer().is(Items.GLASS_BOTTLE),"empty glass returned");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void filteredBucketReleasedOnGroundCreatesOnlyVanillaWater(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(3,2,3));
        h.setBlock(new BlockPos(3,1,3),Blocks.STONE);
        var bucket=(BucketItem)CbcGcModItems.FILTERED_WATER_BUCKET.get();
        h.assertTrue(bucket.emptyContents(h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL),h.getLevel(),pos,
                new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false)),"bucket can pour");
        h.assertTrue(h.getLevel().getFluidState(pos).is(Fluids.WATER),"world loses filtered identity");
        h.assertTrue(h.getLevel().getBlockState(pos).is(Blocks.WATER),"ordinary water block");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void thereIsOnlyOneRearKineticConnection(GameTestHelper h) {
        var basin=fixture(h);
        var block=(CbcGcFilterBasinBlock)basin.getBlockState().getBlock();
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            var state=basin.getBlockState().setValue(CbcGcFilterBasinBlock.HORIZONTAL_FACING,facing);
            var normal=new org.joml.Vector3f(0,0,1).rotateY((float)Math.toRadians(CbcGcRearDrive.degrees(state)));
            var socket=Direction.getNearest(normal.x,normal.y,normal.z);
            h.assertTrue(block.hasShaftTowards(h.getLevel(),basin.getBlockPos(),state,socket),"rendered shaft accepts rotation: "+facing);
            for(Direction side:Direction.values())
                h.assertTrue(block.hasShaftTowards(h.getLevel(),basin.getBlockPos(),state,side)==(side==facing.getOpposite()),"only rear shaft");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=240)
    public static void realRotationProcessesInsideTheBowlWithNoExternalMachine(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        h.runAfterDelay(20,()->{
            h.assertTrue(basin.output.isEmpty(),"no power means no processing");
            var motorPos=POS.south();
            h.setBlock(motorPos,com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.NORTH));
            var motor=(com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity)
                    h.getLevel().getBlockEntity(h.absolutePos(motorPos));
            motor.generatedSpeed.setValue(128);
        });
        h.succeedWhen(()->{
            h.assertValueEqual(basin.output.getFluidAmount(),1000,"rear shaft batch, speed="+basin.getSpeed()+", progress="+basin.progress());
            h.assertValueEqual(CbcGcFilterCartridge.remaining(basin.installedFilter()),2,"one of three uses consumed");
        });
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void bucketsCanFillAndEmptyTheBowlByActualBlockInteraction(GameTestHelper h) {
        var basin=fixture(h);
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(POS)),Direction.UP,h.absolutePos(POS),false);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        basin.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        h.assertValueEqual(basin.input.getFluidAmount(),1000,"bucket goes into bowl, not world");
        h.assertTrue(player.getMainHandItem().is(Items.BUCKET),"empty bucket returned");
        basin.inputItems.setStackInSlot(0,new ItemStack(CbcGcFoundationMaterials.item("laboratory_filter")));
        h.assertTrue(recipe(h,"water_filtering").apply(basin,false),"batch");
        basin.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(player.getMainHandItem().is(CbcGcModItems.FILTERED_WATER_BUCKET.get()),"filtered bucket withdrawn by hand");
        h.assertTrue(basin.output.isEmpty(),"one bucket withdrawn exactly");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void botanicalScreeningAndBlockedItemOutputsAreAtomic(GameTestHelper h) {
        var basin=fixture(h);
        basin.inputItems.setStackInSlot(0,new ItemStack(CbcGcFoundationMaterials.item("laboratory_filter")));
        basin.inputItems.setStackInSlot(1,new ItemStack(CbcGcFoundationMaterials.item("botanical_concentrate")));
        for(int i=0;i<9;i++)basin.outputItems.setStackInSlot(i,new ItemStack(Items.COBBLESTONE,64));
        var recipe=recipe(h,"botanical_screening");
        h.assertFalse(recipe.apply(basin,false),"full item output blocks batch");
        h.assertFalse(basin.inputItems.getStackInSlot(0).isEmpty(),"filter retained");
        h.assertFalse(basin.inputItems.getStackInSlot(1).isEmpty(),"botanical input retained");
        for(int i=0;i<9;i++)basin.outputItems.setStackInSlot(i,ItemStack.EMPTY);
        h.assertTrue(recipe.apply(basin,false),"botanical batch");
        boolean found=false;
        for(int i=0;i<9;i++)found|=basin.outputItems.getStackInSlot(i).is(CbcGcModItems.FILTERED_BOTANICAL_BASE.get());
        h.assertTrue(found,"filtered botanical base returned");
        h.assertValueEqual(spent(basin),0,"botanical batch uses one of three charges");
        h.assertFalse(recipe.apply(basin,false),"no repeat");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void installedFilterVisualTracksRightClickInsertionReloadAndRemoval(GameTestHelper h) {
        var basin=fixture(h);
        h.assertTrue(basin.installedFilter().isEmpty(),"empty basin has no cartridge visual");
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var filter=CbcGcFoundationMaterials.item("laboratory_filter");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(filter));
        var hit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(POS)),Direction.UP,h.absolutePos(POS),false);
        basin.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(player.getMainHandItem().isEmpty(),"survival insertion consumes held filter");
        h.assertTrue(basin.installedFilter().is(filter),"renderer sees the actual inserted cartridge");
        h.assertValueEqual(basin.installedFilter().getCount(),1,"one visual regardless of stack size");
        var reload=new CbcGcFilterBasinBlockEntity(basin.getBlockPos(),basin.getBlockState());
        reload.loadWithComponents(basin.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(reload.installedFilter().is(filter),"visual state survives save/sync data");
        for(int i=0;i<9;i++)basin.inputItems.setStackInSlot(i,ItemStack.EMPTY);
        h.assertTrue(basin.installedFilter().isEmpty(),"removal clears visual");
        basin.outputItems.setStackInSlot(0,new ItemStack(CbcGcModItems.SPENT_LABORATORY_FILTER.get()));
        h.assertTrue(basin.installedFilter().isEmpty(),"spent output is not an installed cartridge");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void threeBatchesExhaustOneFilterAndExportSpentCartridge(GameTestHelper h) {
        var basin=fixture(h);
        basin.inputItems.setStackInSlot(0,new ItemStack(CbcGcFoundationMaterials.item("laboratory_filter"),5));
        basin.input.fill(new FluidStack(Fluids.WATER,4000),FluidAction.EXECUTE);
        var recipe=recipe(h,"water_filtering");
        for(int batch=1;batch<=3;batch++) {
            h.assertTrue(recipe.apply(basin,true),"simulation succeeds");
            h.assertTrue(recipe.apply(basin,false),"batch "+batch);
            h.assertValueEqual(basin.output.getFluidAmount(),batch*1000,"volume after batch");
            h.assertValueEqual(spent(basin),batch==3?1:0,"spent appears only on third batch");
            h.assertValueEqual(basin.filterCount(),batch==3?4:5,"active and reserves counted once");
        }
        h.assertTrue(basin.activeFilter.getStackInSlot(0).isEmpty(),"exhausted filter removed");
        var extracted=basin.itemHandler().extractItem(0,64,false);
        h.assertTrue(extracted.is(CbcGcModItems.SPENT_LABORATORY_FILTER.get()),"automation extracts spent filter");
        h.assertValueEqual(extracted.getCount(),1,"exactly one spent filter");
        h.assertTrue(recipe.apply(basin,false),"next filter automatically used");
        h.assertValueEqual(CbcGcFilterCartridge.remaining(basin.installedFilter()),2,"next filter has two uses");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void filterWearSurvivesReloadRemovalAndReinsertion(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        var recipe=recipe(h,"water_filtering");
        h.assertTrue(recipe.apply(basin,false),"first batch");
        var reload=new CbcGcFilterBasinBlockEntity(basin.getBlockPos(),basin.getBlockState());
        reload.loadWithComponents(basin.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertValueEqual(CbcGcFilterCartridge.remaining(reload.installedFilter()),2,"saved wear");
        var removed=reload.activeFilter.extractItem(0,1,false);
        h.assertValueEqual(CbcGcFilterCartridge.remaining(removed),2,"extraction preserves wear");
        h.assertValueEqual(reload.filterCount(),0,"no hidden filter");
        reload.inputItems.setStackInSlot(0,removed);
        reload.input.fill(new FluidStack(Fluids.WATER,2000),FluidAction.EXECUTE);
        h.assertTrue(recipe.apply(reload,false),"second batch");
        h.assertTrue(recipe.apply(reload,false),"third batch");
        h.assertValueEqual(spent(reload),1,"one spent filter after reinsertion");
        h.assertValueEqual(reload.filterCount(),0,"no new resource from reinserting");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void blockedSpentOutputDoesNotConsumeThirdUse(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        basin.input.fill(new FluidStack(Fluids.WATER,2000),FluidAction.EXECUTE);
        var recipe=recipe(h,"water_filtering");
        h.assertTrue(recipe.apply(basin,false),"first");
        h.assertTrue(recipe.apply(basin,false),"second");
        for(int i=0;i<9;i++)basin.outputItems.setStackInSlot(i,new ItemStack(Items.COBBLESTONE,64));
        h.assertFalse(recipe.apply(basin,true),"third use requires space for spent output");
        h.assertFalse(recipe.apply(basin,false),"blocked batch fails atomically");
        h.assertValueEqual(CbcGcFilterCartridge.remaining(basin.installedFilter()),1,"last use retained");
        h.assertValueEqual(basin.input.getFluidAmount(),1000,"water retained");
        h.assertValueEqual(basin.output.getFluidAmount(),2000,"no new filtered water");
        basin.outputItems.setStackInSlot(0,ItemStack.EMPTY);
        h.assertTrue(recipe.apply(basin,false),"batch resumes after output cleared");
        h.assertValueEqual(spent(basin),1,"spent output created");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void wornCartridgeAndSpentOutputCanBeRemovedByHand(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        var recipe=recipe(h,"water_filtering");
        h.assertTrue(recipe.apply(basin,false),"first batch");
        var player=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"basin-test"));
        var hit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(POS)),Direction.UP,h.absolutePos(POS),false);
        var junk=new ItemStack(Items.DIRT);
        h.assertTrue(basin.itemHandler().insertItem(9,junk,false).is(Items.DIRT),"reject unrelated automation inputs");
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player,h.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        h.assertTrue(basin.activeFilter.getStackInSlot(0).isEmpty(),"shift removes active cartridge");
        ItemStack worn=ItemStack.EMPTY;
        for(int i=0;i<player.getInventory().getContainerSize();i++) {
            var stack=player.getInventory().getItem(i);
            if(stack.is(CbcGcFoundationMaterials.item("laboratory_filter"))) {
                worn=stack.copy();player.getInventory().setItem(i,ItemStack.EMPTY);break;
            }
        }
        h.assertValueEqual(CbcGcFilterCartridge.remaining(worn),2,"removed cartridge still has two uses");
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND,worn);
        basin.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        basin.input.fill(new FluidStack(Fluids.WATER,2000),FluidAction.EXECUTE);
        h.assertTrue(recipe.apply(basin,false)&&recipe.apply(basin,false),"remaining two uses");
        basin.output.drain(4000,FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE));
        player.gameMode.useItemOn(player,h.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        h.assertValueEqual(spent(basin),1,"dry bottle cannot collect the filter");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.gameMode.useItemOn(player,h.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        h.assertValueEqual(spent(basin),0,"empty hand takes spent output");
        boolean found=false;
        for(int i=0;i<player.getInventory().getContainerSize();i++)
            found|=player.getInventory().getItem(i).is(CbcGcModItems.SPENT_LABORATORY_FILTER.get());
        h.assertTrue(found,"spent filter returned to player");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void gogglesShowBothTanksAndInstalledFilter(GameTestHelper h) {
        var basin=fixture(h);
        supply(basin);
        basin.output.fill(new net.neoforged.neoforge.fluids.FluidStack(CbcGcModFluids.FILTERED_WATER.get(),750),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        var lines=new java.util.ArrayList<net.minecraft.network.chat.Component>();
        h.assertTrue(basin.addToGoggleTooltip(lines,false),"basin supplies goggles contents");
        String text=lines.toString();
        h.assertTrue(text.contains("goggles.cbc_gc.filter_basin.input"),"input label");
        h.assertTrue(text.contains("goggles.cbc_gc.filter_basin.output"),"output label");
        h.assertTrue(text.contains("1000")&&text.contains("750")&&text.contains("4000"),"actual amounts and capacity");
        h.assertTrue(text.contains("laboratory_filter"),"installed filter name");
        h.assertTrue(text.contains("goggles.cbc_gc.filter_basin.count")&&text.contains("goggles.cbc_gc.filter_basin.uses")
                &&text.contains("goggles.cbc_gc.filter_basin.spent"),"filter count, resource and spent output");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void bothFluidIdentitiesAndItemsSurviveSaveReload(GameTestHelper h) {
        var basin=fixture(h);supply(basin);
        basin.output.fill(new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),750),FluidAction.EXECUTE);
        var reload=new CbcGcFilterBasinBlockEntity(basin.getBlockPos(),basin.getBlockState());
        reload.loadWithComponents(basin.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(reload.input.getFluid().is(Fluids.WATER),"input identity");
        h.assertTrue(reload.output.getFluid().is(CbcGcModFluids.FILTERED_WATER.get()),"output identity");
        h.assertValueEqual(reload.input.getFluidAmount(),1000,"input volume");
        h.assertValueEqual(reload.output.getFluidAmount(),750,"output volume");
        h.assertFalse(reload.inputItems.getStackInSlot(0).isEmpty(),"cartridge persisted");
        h.succeed();
    }
}
