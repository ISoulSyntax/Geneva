package net.mcreator.cbcgc.gametest;

import java.util.*;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.create.AluminumBasinBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

/** Fictional resource progression only: no medicines or agent effects are changed. */
@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcBaseMaterialsGameTests {
    private static Recipe<?> recipe(GameTestHelper h,String id) {
        return h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc",id))
                .orElseThrow(()->new AssertionError("Missing recipe "+id)).value();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void survivalEntryRecipesLoadAndCasingConsumesOneIngot(GameTestHelper h) {
        var level=h.getLevel();
        var pos=new BlockPos(4,1,4);
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"casing-test"));
        var at=h.absolutePos(pos);
        player.setPos(at.getX()+.5,at.getY()+1,at.getZ()+.5);
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at),
                net.minecraft.core.Direction.UP,at,false);
        for(var entry:Map.of("aluminum_casing",net.minecraft.world.level.block.Blocks.STRIPPED_OAK_LOG,
                "aluminum_casing_from_wood",net.minecraft.world.level.block.Blocks.STRIPPED_BIRCH_WOOD).entrySet()) {
            var r=recipe(h,entry.getKey());
            h.assertTrue(r.getType()==com.simibubi.create.AllRecipeTypes.ITEM_APPLICATION.getType(),"Create application");
            h.setBlock(pos,entry.getValue());
            var stack=new ItemStack(CbcGcModItems.ALUMINUM_INGOT.get(),2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack);
            player.gameMode.useItemOn(player,level,stack,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
            var state=level.getBlockState(at);
            h.assertTrue(state.is(CbcGcModBlocks.ALUMINUM_CASING.get()),"applied to "+entry.getKey());
            h.assertValueEqual(player.getMainHandItem().getCount(),1,"one ingot");
            h.assertTrue(state.getDestroySpeed(level,at)==3 && state.getBlock().getExplosionResistance()==12,"casing strength");
        }
        for(var e:Map.of("filter_basin",CbcGcModItems.FILTER_BASIN.get(),"lab_journal",CbcGcModItems.LAB_JOURNAL.get(),
                "medical_card",CbcGcModItems.MEDICAL_CARD.get()).entrySet())
            h.assertTrue(recipe(h,e.getKey()).getResultItem(level.registryAccess()).is(e.getValue()),"missing "+e.getKey());
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void starterMetalProcessingDoesNotRequireOurMixer(GameTestHelper h) {
        String[] ids={"base_bauxite_milling","base_bauxite_washing","base_alumina_calcining","base_aluminum_smelting","base_aluminum_plate"};
        String[] types={"create:milling","create:splashing","create:mixing","create:mixing","create:pressing"};
        Item[] outputs={CbcGcModItems.BAUXITE_DUST.get(),CbcGcModItems.WASHED_BAUXITE.get(),CbcGcModItems.ALUMINA.get(),
                CbcGcModItems.ALUMINUM_INGOT.get(),CbcGcModItems.ALUMINUM_PLATE.get()};
        for(int i=0;i<ids.length;i++) {
            var r=recipe(h,ids[i]);
            h.assertTrue(r.getResultItem(h.getLevel().registryAccess()).is(outputs[i]),"correct starter output "+ids[i]);
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.RECIPE_TYPE.getKey(r.getType()).toString().equals(types[i]),"vanilla/Create starter station");
            for(var ingredient:r.getIngredients())h.assertTrue(ingredient.getItems().length>0,"registered starter input");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void manualWashingIsRemovedAndFanWashingIsAProcessingRecipe(GameTestHelper h) {
        h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","base_bauxite_washing_manual")).isEmpty(),
                "no bucket crafting alternative");
        h.assertTrue(recipe(h,"base_bauxite_washing") instanceof ProcessingRecipe<?,?>,"real Create fan recipe, not text");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void aluminiumHeatStagesRunInCreateBasinAndRequireHeat(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);
        h.setBlock(pos,AllBlocks.BASIN.getDefaultState());
        var basin=(com.simibubi.create.content.processing.basin.BasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        String[] ids={"base_alumina_calcining","base_aluminum_smelting"};
        Item[] inputs={CbcGcModItems.WASHED_BAUXITE.get(),CbcGcModItems.ALUMINA.get()};
        Item[] outputs={CbcGcModItems.ALUMINA.get(),CbcGcModItems.ALUMINUM_INGOT.get()};
        for(int n=0;n<ids.length;n++) {
            for(int i=0;i<basin.getInputInventory().getSlots();i++)basin.getInputInventory().setStackInSlot(i,ItemStack.EMPTY);
            for(int i=0;i<basin.getOutputInventory().getSlots();i++)basin.getOutputInventory().setStackInSlot(i,ItemStack.EMPTY);
            h.setBlock(new BlockPos(4,0,4),net.minecraft.world.level.block.Blocks.AIR);
            basin.tick(); // Create caches heater state for a tick.
            basin.getInputInventory().setStackInSlot(0,new ItemStack(inputs[n]));
            var r=recipe(h,ids[n]);
            h.assertFalse(BasinRecipe.match(basin,r),"cold basin cannot process "+ids[n]);
            h.setBlock(new BlockPos(4,0,4),AllBlocks.BLAZE_BURNER.getDefaultState()
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.KINDLED));
            basin.tick();
            h.assertTrue(BasinRecipe.match(basin,r),"heated vanilla Create basin matches");
            h.assertTrue(BasinRecipe.apply(basin,r),"actual Create processing");
            boolean found=false;
            for(int i=0;i<basin.getOutputInventory().getSlots();i++)
                found|=basin.getOutputInventory().getStackInSlot(i).is(outputs[n]);
            for(int i=0;i<basin.getInputInventory().getSlots();i++)
                found|=basin.getInputInventory().getStackInSlot(i).is(outputs[n]);
            h.assertTrue(found,"physical intermediate output");
            h.assertFalse(BasinRecipe.apply(basin,r),"no free repeat");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void craftingMachinesUseAluminiumHousingsAndBasinUsesSheets(GameTestHelper h) {
        for(String id:List.of("aluminum_mixer","blood_analyzer","medical_analyzer","reference_station",
                "molecular_analyzer","bio/bio_workbench")) {
            var r=recipe(h,id);
            h.assertTrue(r.getIngredients().stream().anyMatch(i->i.test(new ItemStack(CbcGcModItems.ALUMINUM_CASING.get()))),"aluminium housing: "+id);
            h.assertFalse(r.getIngredients().stream().anyMatch(i->i.test(new ItemStack(AllBlocks.ZINC_BLOCK.asItem()))),"not zinc: "+id);
        }
        h.assertTrue(recipe(h,"aluminum_basin").getIngredients().stream()
                .anyMatch(i->i.test(new ItemStack(CbcGcModItems.ALUMINUM_PLATE.get()))),"sheet basin");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void newBaseMixingRunsInRealBasinWithoutOptionalModIngredients(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);
        h.setBlock(new BlockPos(4,0,4),AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.KINDLED));
        h.setBlock(pos,CbcGcModBlocks.ALUMINUM_BASIN.get().defaultBlockState());
        var basin=(AluminumBasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        String[] ids={"base_vinegar_fermentation","base_distilled_water","base_neutral_solution","base_salt_purifying","base_glucose_preparation"};
        FluidStack[] inputs={new FluidStack(CbcGcModFluids.APPLE_JUICE.get(),500),new FluidStack(Fluids.WATER,1000),
                new FluidStack(CbcGcModFluids.VINEGAR.get(),250),new FluidStack(CbcGcModFluids.DISTILLED_WATER.get(),250),
                new FluidStack(CbcGcModFluids.DISTILLED_WATER.get(),250)};
        Item[] items={Items.BROWN_MUSHROOM,null,Items.CALCITE,CbcGcModItems.SALT.get(),Items.SUGAR};
        for(int n=0;n<ids.length;n++) {
            for(int i=0;i<basin.getInputInventory().getSlots();i++)basin.getInputInventory().setStackInSlot(i,ItemStack.EMPTY);
            for(int i=0;i<basin.getOutputInventory().getSlots();i++)basin.getOutputInventory().setStackInSlot(i,ItemStack.EMPTY);
            for(int i=0;i<8;i++)basin.getBasinFluidCapability().drain(Integer.MAX_VALUE,FluidAction.EXECUTE);
            var r=recipe(h,ids[n]);
            h.assertValueEqual(basin.getBasinFluidCapability().fill(inputs[n],FluidAction.EXECUTE),inputs[n].getAmount(),"input fits");
            if(items[n]!=null)basin.getInputInventory().setStackInSlot(0,new ItemStack(items[n]));
            h.assertTrue(BasinRecipe.match(basin,r),"matches exact base ingredients: "+ids[n]);
            h.assertTrue(BasinRecipe.apply(basin,r),"real processing applies: "+ids[n]);
            h.assertFalse(BasinRecipe.apply(basin,r),"no second free operation");
            var processing=(ProcessingRecipe<?,?>)r;
            if(!processing.getFluidResults().isEmpty()) {
                var expected=processing.getFluidResults().getFirst();int found=0;
                for(int tank=0;tank<basin.getBasinFluidCapability().getTanks();tank++) {
                    var stack=basin.getBasinFluidCapability().getFluidInTank(tank);
                    if(FluidStack.isSameFluidSameComponents(stack,expected))found+=stack.getAmount();
                }
                h.assertValueEqual(found,expected.getAmount(),"fluid output preserved");
            }else {
                var expected=r.getResultItem(h.getLevel().registryAccess());int found=0;
                for(int i=0;i<basin.getOutputInventory().getSlots();i++) {
                    var stack=basin.getOutputInventory().getStackInSlot(i);
                    if(ItemStack.isSameItemSameComponents(stack,expected))found+=stack.getCount();
                }
                h.assertValueEqual(found,expected.getCount(),"physical material output preserved");
            }
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void rockSaltDepositsHaveActualLootAndWorldgenEntries(GameTestHelper h) {
        var state=CbcGcModBlocks.ROCK_SALT_ORE.get().defaultBlockState();
        h.assertTrue(state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),"pickaxe tag");
        h.assertTrue(state.is(net.minecraft.tags.BlockTags.NEEDS_STONE_TOOL),"stone tier required");
        var drops=Block.getDrops(state,h.getLevel(),h.absolutePos(new BlockPos(2,1,2)),null,null,new ItemStack(Items.STONE_PICKAXE));
        int salt=drops.stream().filter(s->s.is(CbcGcModItems.ROCK_SALT.get())).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(salt>=2 && salt<=4,"real loot table yields rock salt");
        var id=ResourceLocation.fromNamespaceAndPath("cbc_gc","rock_salt_ore");
        h.assertTrue(h.getLevel().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id),"configured deposit");
        h.assertTrue(h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE).containsKey(id),"placed deposit");
        h.succeed();
    }
    private CbcGcBaseMaterialsGameTests() {}
}
