package net.mcreator.cbcgc.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.create.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcPharmaGameTests {
    private static Recipe<?> recipe(GameTestHelper h,String name) {
        return h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","pharma/"+name))
                .orElseThrow(()->new AssertionError("Missing recipe: "+name)).value();
    }
    private static CbcGcPharmaBlockEntity machine(GameTestHelper h,int x,Block block) {
        var pos=new BlockPos(x,2,4);
        h.setBlock(pos,block.defaultBlockState());
        var be=(CbcGcPharmaBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        h.assertTrue(h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,be.getBlockPos(),Direction.DOWN)==be.items(),
                "hopper access is registered");
        return be;
    }
    private static void power(GameTestHelper h,int x) {
        var pos=new BlockPos(x,2,5);
        h.setBlock(pos,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.NORTH));
        var motor=(CreativeMotorBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        motor.generatedSpeed.setValue(128);
    }
    private static void feed(GameTestHelper h,CbcGcPharmaBlockEntity be,ItemStack stack) {
        h.assertFalse(stack.isEmpty(),"source produced material");
        h.assertTrue(ItemHandlerHelper.insertItemStacked(be.items(),stack,false).isEmpty(),"accepted "+stack);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void threeSolutionsFromMixerToSterileAmpoules(GameTestHelper h) {
        var pos=new BlockPos(4,2,4);
        h.setBlock(pos,CbcGcModBlocks.ALUMINUM_BASIN.get().defaultBlockState());
        var basin=(AluminumBasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var tanks=basin.getBasinFluidCapability();
        var items=CbcGcModItems.PHARMACY;
        var level=h.getLevel();
        for(var dose:net.mcreator.cbcgc.bio.CbcGcInjection.values()) {
            var auxiliary=switch(dose) {
                case TRANEXAMIC -> CbcGcFoundationMaterials.item("laboratory_filter");
                case ONDANSETRON -> CbcGcModItems.PURIFIED_SALT.get();
                case PARACETAMOL -> CbcGcModItems.GLUCOSE.get();
            };
            basin.getInputInventory().setStackInSlot(0,new ItemStack(items.get(dose.id+"_substance").get()));
            basin.getInputInventory().setStackInSlot(1,new ItemStack(auxiliary));
            tanks.fill(new FluidStack(CbcGcModFluids.DISTILLED_WATER.get(),1000),FluidAction.EXECUTE);
            var mix=recipe(h,dose.id+"_solution");
            h.assertTrue(BasinRecipe.match(basin,mix) && BasinRecipe.apply(basin,mix),"mix "+dose);
            var liquid=tanks.drain(1000,FluidAction.EXECUTE);
            h.assertValueEqual(liquid.getAmount(),1000,"one bucket");
            var bucket=new ItemStack(liquid.getFluid().getBucket()).getCapability(Capabilities.FluidHandler.ITEM);
            h.assertTrue(bucket!=null && FluidStack.matches(liquid,bucket.getFluidInTank(0)),"bucket preserves "+dose);
            var blank=new ItemStack(items.get("sterile_ampoule").get());
            h.assertValueEqual(FillingBySpout.getRequiredAmountForItem(level,blank,liquid),250,"spout charge");
            var ampoule=FillingBySpout.fillItem(level,250,blank,liquid);
            h.assertTrue(ampoule.is(items.get(dose.id+"_ampoule").get()) && blank.isEmpty(),"one filled ampoule");
            h.assertValueEqual(liquid.getAmount(),750,"one charge consumed");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void pharmaceuticalLiquidsMixAndKeepTheirBucketIdentity(GameTestHelper h) {
        var pos=new BlockPos(4,2,4);
        h.setBlock(pos.below(),AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.KINDLED));
        h.setBlock(pos,CbcGcModBlocks.ALUMINUM_BASIN.get().defaultBlockState());
        var basin=(AluminumBasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var tanks=basin.getBasinFluidCapability();
        for(boolean paste:new boolean[]{true,false}) {
            var name=paste?"starch_paste":"coating_solution";
            var fluid=paste?CbcGcModFluids.STARCH_PASTE.get():CbcGcModFluids.COATING_SOLUTION.get();
            var bucket=paste?CbcGcModItems.STARCH_PASTE_BUCKET.get():CbcGcModItems.COATING_SOLUTION_BUCKET.get();
            basin.getInputInventory().setStackInSlot(0,new ItemStack(paste?CbcGcModItems.STARCH.get():CbcGcModItems.CELLULOSE.get()));
            if(paste)tanks.fill(new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),1000),FluidAction.EXECUTE);
            else {
                tanks.fill(new FluidStack(CbcGcModFluids.DISTILLED_WATER.get(),750),FluidAction.EXECUTE);
                tanks.fill(new FluidStack(CbcGcModFluids.GLYCEROL.get(),250),FluidAction.EXECUTE);
            }
            h.assertTrue(BasinRecipe.match(basin,recipe(h,name)) && BasinRecipe.apply(basin,recipe(h,name)),name);
            var drained=tanks.drain(new FluidStack(fluid,1000),FluidAction.EXECUTE);
            h.assertValueEqual(drained.getAmount(),1000,"one bucket from mixer");
            h.assertTrue(fluid.getBucket()==bucket && fluid.defaultFluidState().createLegacyBlock().getFluidState().is(fluid),"source and bucket");
            var held=new ItemStack(bucket).getCapability(Capabilities.FluidHandler.ITEM);
            h.assertTrue(held!=null && FluidStack.matches(drained,held.getFluidInTank(0)),"bucket transport");
            recipe(h,"fill_"+name+"_bucket");
            recipe(h,"empty_"+name+"_bucket");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=340)
    public static void realRotationFromAutoclaveToDressingKit(GameTestHelper h) {
        var level=h.getLevel();
        for(var station:CbcGcPharmaStation.values()) {
            var r=recipe(h,station.blockId);
            h.assertTrue(r.getResultItem(level.registryAccess()).is(net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .get(ResourceLocation.fromNamespaceAndPath("cbc_gc",station.blockId))),"craftable "+station.blockId);
            h.assertTrue(r.getIngredients().stream().anyMatch(i->i.test(new ItemStack(CbcGcModItems.ALUMINUM_CASING.get()))),
                    "uses aluminium casing");
        }
        var auto=machine(h,2,CbcGcModBlocks.AUTOCLAVE.get());
        var pack=machine(h,6,CbcGcModBlocks.PHARMA_PACKER.get());
        feed(h,auto,new ItemStack(CbcGcFoundationMaterials.item("dressing_blank")));
        var vessel=new ItemStack(CbcGcFoundationMaterials.item("ceramic_lab_vessel"));
        var pipe=level.getCapability(Capabilities.FluidHandler.BLOCK,auto.getBlockPos(),Direction.UP);
        h.assertValueEqual(pipe.fill(new FluidStack(Fluids.WATER,500),FluidAction.EXECUTE),0,"plain water rejected");
        h.assertValueEqual(pipe.fill(new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),500),FluidAction.EXECUTE),500,"pipe");
        feed(h,pack,new ItemStack(CbcGcFoundationMaterials.item("linen_fabric")));
        h.runAfterDelay(10,()->{
            h.assertTrue(auto.items().getStackInSlot(0).isEmpty() && pipe.getFluidInTank(0).getAmount()==500,"no power");
            power(h,2);power(h,6);
        });
        h.runAfterDelay(110,()->{
            feed(h,pack,auto.items().extractItem(0,1,false));
            feed(h,auto,vessel);
            h.assertValueEqual(pipe.getFluidInTank(0).getAmount(),250,"one water charge");
        });
        h.runAfterDelay(210,()->feed(h,pack,auto.items().extractItem(0,1,false)));
        h.succeedWhen(()->{
            h.assertTrue(pack.items().getStackInSlot(0).is(CbcGcModItems.EMERGENCY_STABILIZER.get()),"assembled kit");
            h.assertTrue(pipe.getFluidInTank(0).isEmpty(),"second water charge");
            for(int i=1;i<pack.items().getSlots();i++)h.assertTrue(pack.items().getStackInSlot(i).isEmpty(),"paid once");
        });
    }
    @GameTest(template="empty",timeoutTicks=580)
    public static void aspirinRunsThroughReactorMixerPressAndPacker(GameTestHelper h) {
        var reactor=machine(h,2,CbcGcModBlocks.PHARMA_REACTOR.get());
        var press=machine(h,4,CbcGcModBlocks.TABLET_PRESS.get());
        var pack=machine(h,6,CbcGcModBlocks.PHARMA_PACKER.get());
        var pos=new BlockPos(4,2,2);
        h.setBlock(pos,CbcGcModBlocks.ALUMINUM_BASIN.get().defaultBlockState());
        var basin=(AluminumBasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var items=CbcGcModItems.PHARMACY;
        feed(h,reactor,new ItemStack(items.get("salicylate_fraction").get()));
        feed(h,reactor,new ItemStack(items.get("acetyl_cartridge").get()));
        feed(h,pack,new ItemStack(items.get("blister_stock").get()));
        power(h,2);power(h,4);power(h,6);
        h.runAfterDelay(145,()->{
            var powder=reactor.items().extractItem(0,2,false);
            h.assertTrue(powder.is(items.get("aspirin_substance").get()),"aspirin active ingredient");
            basin.getInputInventory().setStackInSlot(0,powder);
            basin.getInputInventory().setStackInSlot(1,new ItemStack(CbcGcModItems.TABLET_BLEND.get(),2));
            for(int i=0;i<2;i++)h.assertTrue(BasinRecipe.apply(basin,recipe(h,"aspirin_granules")),"granulation in real basin");
            feed(h,press,basin.getOutputInventory().extractItem(0,64,false));
        });
        for(int i=0;i<8;i++)h.runAfterDelay(195+45*i,()->{
            var tablet=press.items().extractItem(0,64,false);
            h.assertTrue(tablet.getMaxStackSize()==1 && tablet.getCount()==1,"one loose tablet");
            feed(h,pack,tablet);
        });
        h.succeedWhen(()->{
            h.assertTrue(pack.items().getStackInSlot(0).is(items.get("aspirin").get()),"finished blister");
            for(int i=1;i<pack.items().getSlots();i++)h.assertTrue(pack.items().getStackInSlot(i).isEmpty(),"all eight and foil consumed");
        });
    }
    @GameTest(template="empty",timeoutTicks=150)
    public static void packerFillsCapsulesAndSeparatesThemFromTablets(GameTestHelper h) {
        var pack=machine(h,4,CbcGcModBlocks.PHARMA_PACKER.get());
        var items=CbcGcModItems.PHARMACY;
        String drug="dextromethorphan";
        feed(h,pack,new ItemStack(items.get("capsule_shell").get()));
        feed(h,pack,new ItemStack(items.get(drug+"_granules").get()));
        power(h,4);
        h.runAfterDelay(70,()->{
            var capsule=pack.items().extractItem(0,1,false);
            h.assertTrue(capsule.is(items.get(drug+"_capsule").get()) && capsule.getMaxStackSize()==1,"loose capsule");
            for(int i=0;i<8;i++)feed(h,pack,capsule.copy());
            h.assertFalse(ItemHandlerHelper.insertItemStacked(pack.items(),new ItemStack(items.get(drug+"_tablet").get()),false)
                    .isEmpty(),"same drug, wrong form");
            feed(h,pack,new ItemStack(items.get("blister_stock").get()));
        });
        h.succeedWhen(()->h.assertTrue(pack.items().getStackInSlot(0).is(items.get(drug+"_capsule_blister").get()),"capsule pack"));
    }
    @GameTest(template="empty",timeoutTicks=150)
    public static void packerReservesFoilAndRejectsMixedTablets(GameTestHelper h) {
        var pack=machine(h,4,CbcGcModBlocks.PHARMA_PACKER.get());
        h.assertValueEqual(pack.items().getSlots(),10,"nine inputs and output exposed to automation");
        var items=CbcGcModItems.PHARMACY;
        var tablet=new ItemStack(items.get("ondansetron_tablet").get());
        for(int i=0;i<7;i++)feed(h,pack,tablet.copy());
        h.assertFalse(ItemHandlerHelper.insertItemStacked(pack.items(),new ItemStack(items.get("aspirin_tablet").get()),false).isEmpty(),"wrong drug");
        power(h,4);
        h.runAfterDelay(40,()->{
            feed(h,pack,tablet.copy());
            h.assertFalse(ItemHandlerHelper.insertItemStacked(pack.items(),tablet.copy(),false).isEmpty(),"ninth rejected");
            feed(h,pack,new ItemStack(items.get("blister_stock").get()));
        });
        h.succeedWhen(()->h.assertTrue(pack.items().getStackInSlot(0).is(items.get("ondansetron").get()),"blister"));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyPackerRetainsContentsAndGainsTabletSlots(GameTestHelper h) {
        var old=machine(h,4,CbcGcModBlocks.PHARMA_PACKER.get());
        var items=CbcGcModItems.PHARMACY;
        feed(h,old,new ItemStack(items.get("blister_stock").get()));
        var lookup=h.getLevel().registryAccess();
        var saved=old.saveWithFullMetadata(lookup);
        saved.getCompound("Input").putInt("Size",4);
        var loaded=(CbcGcPharmaBlockEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                old.getBlockPos(),old.getBlockState(),saved,lookup);
        h.getLevel().setBlockEntity(loaded);
        for(int i=0;i<8;i++)feed(h,loaded,new ItemStack(items.get("aspirin_tablet").get()));
        h.assertTrue(loaded.items().getStackInSlot(1).is(items.get("blister_stock").get()),"legacy input preserved");
        h.assertTrue(loaded.items().getStackInSlot(9).is(items.get("aspirin_tablet").get()),"last slot writable");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=320)
    public static void autoclaveHoldsInputsAcrossReloadAndBlockedOutput(GameTestHelper h) {
        var be=machine(h,4,CbcGcModBlocks.AUTOCLAVE.get());
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var hit=new BlockHitResult(Vec3.atCenterOf(be.getBlockPos()),Direction.UP,be.getBlockPos(),false);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.FILTERED_WATER_BOTTLE.get()));
        be.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE),"empty bottle returned");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcFoundationMaterials.item("dressing_blank")));
        be.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(player.getMainHandItem().isEmpty(),"manual load");
        power(h,4);
        var lookup=h.getLevel().registryAccess();
        java.util.function.Supplier<CbcGcPharmaBlockEntity> current=()->
                (CbcGcPharmaBlockEntity)h.getLevel().getBlockEntity(be.getBlockPos());
        h.runAfterDelay(45,()->{
            // Load a new BE as on chunk read. The placed instance carries Create's movement flag.
            var saved=be.saveWithFullMetadata(lookup);
            h.assertTrue(saved.getDouble("Progress")>0 && saved.getDouble("Progress")<160,"partial batch");
            var loaded=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(be.getBlockPos(),be.getBlockState(),saved,lookup);
            h.assertTrue(loaded instanceof CbcGcPharmaBlockEntity,"station deserialized");
            h.getLevel().setBlockEntity(loaded);
            h.assertTrue(current.get().getSpeed()!=0,"drive after reload");
        });
        h.runAfterDelay(105,()->{
            var loaded=current.get();
            h.assertTrue(loaded.items().getStackInSlot(0).is(CbcGcModItems.STERILE_DRESSING.get()),
                    "resumed batch: "+loaded.saveWithoutMetadata(lookup));
            feed(h,loaded,new ItemStack(CbcGcFoundationMaterials.item("ceramic_lab_vessel")));
            loaded.water().fill(new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),250),FluidAction.EXECUTE);
        });
        h.runAfterDelay(205,()->{
            var loaded=current.get();
            h.assertValueEqual(loaded.water().getFluidAmount(),250,"blocked output preserves water");
            h.assertTrue(loaded.items().extractItem(1,1,false).isEmpty(),"cannot siphon inputs");
            loaded.getBlockState().useWithoutItem(h.getLevel(),player,hit);
            h.assertTrue(player.getInventory().contains(new ItemStack(CbcGcModItems.STERILE_DRESSING.get())),"empty hand collects output");
        });
        h.succeedWhen(()->{
            h.assertTrue(current.get().items().getStackInSlot(0).is(CbcGcModItems.STERILE_VESSEL.get()),"unblocked output");
            h.assertTrue(current.get().water().isEmpty(),"one charge spent");
        });
    }
    @GameTest(template="empty",timeoutTicks=180)
    public static void packerRejectsJunkAndReservesSpaceForOtherInputs(GameTestHelper h) {
        var pack=machine(h,4,CbcGcModBlocks.PHARMA_PACKER.get());
        h.assertTrue(pack.water()==null,"dry station");
        h.assertFalse(pack.items().isItemValid(1,new ItemStack(Items.DIRT)),"reject unrelated item");
        var stack=new ItemStack(CbcGcModItems.STERILE_DRESSING.get(),64);
        h.assertFalse(pack.items().insertItem(0,stack,false).isEmpty(),"output is extract-only");
        feed(h,pack,stack.copy());
        h.assertValueEqual(ItemHandlerHelper.insertItemStacked(pack.items(),stack,false).getCount(),64,"no flooding");
        feed(h,pack,new ItemStack(CbcGcModItems.STERILE_VESSEL.get()));
        power(h,4);
        h.runAfterDelay(90,()->{
            h.assertTrue(pack.items().getStackInSlot(0).isEmpty(),"incomplete kit waits");
            feed(h,pack,new ItemStack(CbcGcFoundationMaterials.item("linen_fabric")));
        });
        h.succeedWhen(()->{
            h.assertValueEqual(pack.items().getStackInSlot(1).getCount(),63,"one dressing consumed");
            h.assertTrue(pack.items().getStackInSlot(0).is(CbcGcModItems.EMERGENCY_STABILIZER.get()),"finished kit");
        });
    }
}
