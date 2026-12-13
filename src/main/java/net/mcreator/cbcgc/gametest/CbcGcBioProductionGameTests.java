package net.mcreator.cbcgc.gametest;

import com.simibubi.create.content.processing.basin.BasinRecipe;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.create.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcBioProductionGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void aluminumMixerSharesOrdinaryStressButNotSpeed(GameTestHelper h) {
        var a=new BlockPos(2,2,2);var b=new BlockPos(6,2,6);
        h.setBlock(a,CbcGcModBlocks.ALUMINUM_MIXER.get().defaultBlockState());
        h.setBlock(b,com.simibubi.create.AllBlocks.MECHANICAL_MIXER.getDefaultState());
        var aluminum=(AluminumMixerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(a));
        var ordinary=(com.simibubi.create.content.kinetics.base.KineticBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(b));
        aluminum.setSpeed(120);ordinary.setSpeed(120);
        h.assertTrue(ordinary.calculateStressApplied()>0 && ordinary.calculateStressApplied()==aluminum.calculateStressApplied(),
                "same stress impact as installed Create mixer");
        h.assertTrue(aluminum.getSpeed()==20 && ordinary.getSpeed()==120,"existing sixfold slowdown retained");
        h.succeed();
    }
    private static final List<String> MIXING=List.of("organic_concentrate_from_crops","organic_concentrate_from_scraps",
            "basic_amino_acid_kit","basic_nucleotide_kit","purified_amino_acid_kit","purified_nucleotide_kit",
            "precision_amino_acid_kit","precision_nucleotide_kit");
    private static final List<String> CHASSIS=List.of("genome_dsdna","genome_ssrna_plus","capsid_icosahedral",
            "capsid_helical","envelope_naked","envelope_lipid","surface_classic","surface_enzymatic");
    private static Recipe<?> recipe(GameTestHelper h,String id) {
        return h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","bio/"+id))
                .orElseThrow(()->new AssertionError("Recipe failed to load: "+id)).value();
    }
    private static AluminumBasinBlockEntity basin(GameTestHelper h) {
        var pos=new BlockPos(4,1,4); h.setBlock(pos,CbcGcModBlocks.ALUMINUM_BASIN.get().defaultBlockState());
        return (AluminumBasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
    }
    private static int count(net.neoforged.neoforge.items.IItemHandler inventory) {
        int count=0; for(int i=0;i<inventory.getSlots();i++) count+=inventory.getStackInSlot(i).getCount(); return count;
    }
    private static void fill(GameTestHelper h,AluminumBasinBlockEntity basin,Recipe<?> recipe) {
        for(var ingredient:recipe.getIngredients()) {
            h.assertTrue(ingredient.getItems().length>0,"ingredient resolves to an actual registered item");
            var rest=ItemHandlerHelper.insertItemStacked(basin.getInputInventory(),ingredient.getItems()[0].copyWithCount(1),false);
            h.assertTrue(rest.isEmpty(),"all recipe inputs fit in the actual basin");
        }
    }
    private static CraftingInput grid(List<ItemStack> ingredients) {
        var grid=new ArrayList<ItemStack>(Collections.nCopies(9,ItemStack.EMPTY));
        for(int i=0;i<ingredients.size();i++) grid.set(i,ingredients.get(i));
        return CraftingInput.of(3,3,grid);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allProductionRecipesResolveAndUseExistingMixerType(GameTestHelper h) {
        for(String id:MIXING) {
            var r=recipe(h,id);
            h.assertTrue(r instanceof AluminumMixingRecipe && r.getType()==CbcGcRecipeTypes.ALUMINUM_MIXING,"production uses our existing aluminum mixer");
            h.assertTrue(((AluminumMixingRecipe)r).getProcessingDuration()>0,"recipe has processing duration");
            h.assertFalse(r.getResultItem(h.getLevel().registryAccess()).isEmpty(),"recipe has a real output");
            for(var ingredient:r.getIngredients()) h.assertTrue(ingredient.getItems().length>0,"no invented ingredient IDs");
        }
        for(String id:CHASSIS) h.assertTrue(recipe(h,id) instanceof CraftingRecipe,"all eight chassis parts have crafting recipes");
        h.assertTrue(recipe(h,"bio_workbench") instanceof CraftingRecipe,"workbench has a survival recipe");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allEightMixingRecipesConsumeRealBasinInputsAndProduceOutput(GameTestHelper h) {
        var basin=basin(h);
        for(String id:MIXING) {
            for(int i=0;i<basin.getInputInventory().getSlots();i++) basin.getInputInventory().setStackInSlot(i,ItemStack.EMPTY);
            for(int i=0;i<basin.getOutputInventory().getSlots();i++) basin.getOutputInventory().setStackInSlot(i,ItemStack.EMPTY);
            var r=recipe(h,id); fill(h,basin,r);
            int before=count(basin.getInputInventory());
            h.assertTrue(BasinRecipe.match(basin,r),"actual basin matches "+id);
            h.assertValueEqual(count(basin.getInputInventory()),before,"match simulation does not consume inputs");
            h.assertTrue(BasinRecipe.apply(basin,r),"Create processing applies "+id);
            h.assertValueEqual(count(basin.getInputInventory()),0,"exact inputs consumed once for "+id);
            var expected=r.getResultItem(h.getLevel().registryAccess()); int output=0;
            for(int i=0;i<basin.getOutputInventory().getSlots();i++) {
                var stack=basin.getOutputInventory().getStackInSlot(i);
                if(ItemStack.isSameItemSameComponents(stack,expected)) output+=stack.getCount();
            }
            h.assertValueEqual(output,expected.getCount(),"correct physical output count for "+id);
            h.assertFalse(BasinRecipe.apply(basin,r),"reapplying without new ingredients cannot duplicate output");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void insufficientIngredientsOrFullOutputNeverPartiallySpendKits(GameTestHelper h) {
        var basin=basin(h); var r=recipe(h,"purified_amino_acid_kit");
        basin.getInputInventory().setStackInSlot(0,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get()));
        h.assertFalse(BasinRecipe.apply(basin,r),"incomplete recipe cannot run");
        h.assertValueEqual(count(basin.getInputInventory()),1,"failed recipe does not consume existing kit");
        basin.getInputInventory().setStackInSlot(0,ItemStack.EMPTY); fill(h,basin,r);
        for(int i=0;i<basin.getOutputInventory().getSlots();i++) basin.getOutputInventory().setStackInSlot(i,new ItemStack(Items.STONE,64));
        h.assertFalse(BasinRecipe.apply(basin,r),"full output prevents processing");
        h.assertValueEqual(count(basin.getInputInventory()),r.getIngredients().size(),"blocked output preserves every ingredient");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void chassisCraftingUsesKitsWithoutGivingComponentsQuality(GameTestHelper h) {
        for(String id:CHASSIS) {
            var r=(CraftingRecipe)recipe(h,id);
            var ingredients=new ArrayList<ItemStack>();
            for(var ingredient:r.getIngredients()) ingredients.add(ingredient.getItems()[0].copyWithCount(1));
            var input=grid(ingredients);
            h.assertTrue(r.matches(input,h.getLevel()),"actual crafting grid matches "+id);
            var result=r.assemble(input,h.getLevel().registryAccess());
            h.assertTrue(ItemStack.isSameItemSameComponents(result,new ItemStack(result.getItem())),"chassis has no inherited kit quality or custom state");
            long nucleotideCount=ingredients.stream().filter(s->s.is(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get())).count();
            long aminoCount=ingredients.stream().filter(s->s.is(CbcGcModItems.BASIC_AMINO_ACID_KIT.get())).count();
            h.assertTrue(id.startsWith("genome_")?nucleotideCount==2 && aminoCount==0:aminoCount>0 && nucleotideCount==0,"genome uses nucleotides, protein chassis uses amino kits");
            ingredients.set(0,ItemStack.EMPTY);
            h.assertFalse(r.matches(grid(ingredients),h.getLevel()),"missing kit rejects crafting "+id);
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void workbenchRecipesCraftAndRecipeBookUnlocksLoad(GameTestHelper h) {
        var r=(CraftingRecipe)recipe(h,"bio_workbench");
        var ingredients=new ArrayList<ItemStack>();
        for(var ingredient:r.getIngredients()) ingredients.add(ingredient.getItems()[0].copyWithCount(1));
        var input=grid(ingredients);
        h.assertTrue(r.matches(input,h.getLevel()),"shaped workbench recipe matches its real crafting grid");
        var output=r.assemble(input,h.getLevel().registryAccess());
        h.assertTrue(output.is(CbcGcModItems.BIO_WORKBENCH.get()),"correct laboratory variant crafted");
        var unlocks=new ArrayList<>(CHASSIS); unlocks.add("bio_workbench");
        for(String id:unlocks) h.assertTrue(h.getLevel().getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath("cbc_gc","recipes/bio/"+id))!=null,"recipe-book advancement loads for "+id);
        h.succeed();
    }
}
