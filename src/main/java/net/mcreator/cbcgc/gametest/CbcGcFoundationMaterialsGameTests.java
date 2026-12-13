package net.mcreator.cbcgc.gametest;

import java.util.*;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.actors.harvester.HarvesterMovementBehaviour;
import com.simibubi.create.content.processing.basin.*;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcFoundationMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcFoundationMaterialsGameTests {
    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,name);
    }
    private static List<RecipeHolder<?>> recipes(GameTestHelper h) {
        return h.getLevel().getRecipeManager().getRecipes().stream()
                .filter(r->r.id().getNamespace().equals(CbcGcMod.MODID) && r.id().getPath().startsWith("foundation/")).toList();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allFoundationRecipesResolveAsRealCreateOperations(GameTestHelper h) {
        var recipes=recipes(h);
        h.assertValueEqual(recipes.size(),20,"all new machine recipes loaded");
        for(var holder:recipes) {
            var r=holder.value();
            h.assertTrue(r instanceof ProcessingRecipe<?,?>,"real Create recipe: "+holder.id());
            h.assertFalse(r.getResultItem(h.getLevel().registryAccess()).isEmpty(),"registered output");
            for(var ingredient:r.getIngredients())h.assertTrue(ingredient.getItems().length>0,"registered input: "+holder.id());
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void mineralVariantsDropTheirOwnRawMaterialsAndHaveMiningTags(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(4,1,4));
        for(String mineral:CbcGcFoundationMaterials.MINERALS)
            for(String prefix:List.of("","deepslate_")) {
                var state=CbcGcFoundationMaterials.block(prefix+mineral+"_ore").defaultBlockState();
                h.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE),"pickaxe tag");
                h.assertTrue(state.is(BlockTags.NEEDS_STONE_TOOL),"stone tier");
                var drops=Block.getDrops(state,h.getLevel(),pos,null,null,new ItemStack(Items.STONE_PICKAXE));
                int count=drops.stream().filter(s->s.is(CbcGcFoundationMaterials.item("raw_"+mineral))).mapToInt(ItemStack::getCount).sum();
                h.assertTrue(count>=1 && count<=3,"own mineral loot: "+mineral);
            }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void cropsGrowWithBonemealAndHaveRenewableSeedAndProduceLoot(GameTestHelper h) {
        String[] produce={"flax_stalk","chamomile_flowers","aloe_leaf"};
        for(int n=0;n<3;n++) {
            String name=CbcGcFoundationMaterials.CROPS.get(n);
            String harvest=produce[n];
            var crop=(CropBlock)CbcGcFoundationMaterials.block(name);
            var pos=new BlockPos(3+n*2,2,4);
            var absolute=h.absolutePos(pos);
            h.setBlock(new BlockPos(3+n*2,1,4),Blocks.FARMLAND);
            h.setBlock(pos,crop.defaultBlockState());
            var immature=Block.getDrops(crop.defaultBlockState(),h.getLevel(),absolute,null);
            h.assertValueEqual(immature.stream().filter(s->s.is(CbcGcFoundationMaterials.item(name+"_seeds"))).mapToInt(ItemStack::getCount).sum(),1,"immature seed returned");
            h.assertFalse(immature.stream().anyMatch(s->s.is(CbcGcFoundationMaterials.item(harvest))),"no early produce");
            for(int i=0;i<4;i++)crop.performBonemeal(h.getLevel(),h.getLevel().random,absolute,h.getLevel().getBlockState(absolute));
            var mature=h.getLevel().getBlockState(absolute);
            h.assertTrue(crop.isMaxAge(mature),"vanilla bonemeal reaches maturity");
            var drops=Block.getDrops(mature,h.getLevel(),absolute,null);
            int seeds=drops.stream().filter(s->s.is(CbcGcFoundationMaterials.item(name+"_seeds"))).mapToInt(ItemStack::getCount).sum();
            int harvested=drops.stream().filter(s->s.is(CbcGcFoundationMaterials.item(harvest))).mapToInt(ItemStack::getCount).sum();
            h.assertValueEqual(seeds,2,"renewable seeds");
            h.assertTrue(harvested>=1 && harvested<=3,"mature produce");
            h.assertTrue(CbcGcFoundationMaterials.item(name+"_seeds") instanceof ItemNameBlockItem,"plantable seed item");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void naturalSoilsAndCreateHarvesterRecognizeTheCrops(GameTestHelper h) {
        var pos=new BlockPos(4,2,4);
        var absolute=h.absolutePos(pos);
        var harvester=new HarvesterMovementBehaviour();
        for(String name:CbcGcFoundationMaterials.CROPS) {
            var crop=(CropBlock)CbcGcFoundationMaterials.block(name);
            var state=crop.getStateForAge(7);
            h.setBlock(new BlockPos(4,1,4),name.equals("aloe")?Blocks.SAND:Blocks.GRASS_BLOCK);
            h.setBlock(pos,state);
            h.assertTrue(state.canSurvive(h.getLevel(),absolute),"can grow where its wild patch places it");
            h.assertTrue(harvester.isValidCrop(h.getLevel(),absolute,state),"Create harvests mature crop");
            h.assertFalse(harvester.isValidCrop(h.getLevel(),absolute,crop.getStateForAge(0)),"Create leaves immature crop");
            h.setBlock(new BlockPos(4,1,4),Blocks.STONE);
            h.assertFalse(state.canSurvive(h.getLevel(),absolute),"stone is not planting soil");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allBasinFoundationOperationsConsumeInputsAndProducePhysicalOutputs(GameTestHelper h) {
        for(var holder:recipes(h)) {
            if(!(holder.value() instanceof BasinRecipe r))continue;
            var pos=new BlockPos(4,2,4);
            h.setBlock(pos,Blocks.AIR);
            h.setBlock(new BlockPos(4,1,4),AllBlocks.BLAZE_BURNER.getDefaultState()
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.KINDLED));
            h.setBlock(pos,AllBlocks.BASIN.getDefaultState());
            var basin=(BasinBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
            int slot=0;
            for(var ingredient:r.getIngredients())
                basin.getInputInventory().setStackInSlot(slot++,ingredient.getItems()[0].copyWithCount(1));
            var fluids=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,h.absolutePos(pos),null);
            for(var ingredient:r.getFluidIngredients()) {
                var fluid=ingredient.getFluids()[0].copy();
                h.assertValueEqual(fluids.fill(fluid,FluidAction.EXECUTE),fluid.getAmount(),"fluid fits "+holder.id());
            }
            h.assertTrue(BasinRecipe.match(basin,r),"Create basin matches "+holder.id());
            h.assertTrue(BasinRecipe.apply(basin,r),"Create basin processes "+holder.id());
            h.assertFalse(BasinRecipe.apply(basin,r),"no free repeat "+holder.id());
            var expected=r.getResultItem(h.getLevel().registryAccess());
            int count=0;
            for(var inv:List.of(basin.getInputInventory(),basin.getOutputInventory()))
                for(int i=0;i<inv.getSlots();i++) {
                    var stack=inv.getStackInSlot(i);
                    if(ItemStack.isSameItemSameComponents(stack,expected))count+=stack.getCount();
                }
            h.assertValueEqual(count,expected.getCount(),"real output "+holder.id());
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void sixWorldgenFeaturesAreRegistered(GameTestHelper h) {
        var configured=h.getLevel().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var placed=h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for(String mineral:CbcGcFoundationMaterials.MINERALS) {
            h.assertTrue(configured.containsKey(id(mineral+"_ore")),"mineral configured");
            h.assertTrue(placed.containsKey(id(mineral+"_ore")),"mineral placed");
        }
        for(String crop:CbcGcFoundationMaterials.CROPS) {
            h.assertTrue(configured.containsKey(id("wild_"+crop)),"wild crop configured");
            h.assertTrue(placed.containsKey(id("wild_"+crop)),"wild crop placed");
        }
        h.succeed();
    }
    private CbcGcFoundationMaterialsGameTests() {}
}
