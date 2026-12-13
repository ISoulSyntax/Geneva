package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcChassisGameTests {
    private static ItemStack[] chassis(Item genome,Item capsid,Item envelope,Item surface) {
        return new ItemStack[]{new ItemStack(genome),new ItemStack(capsid),new ItemStack(envelope),new ItemStack(surface)};
    }
    private static int[] levels(String... ids) {
        int[] levels=new int[CbcGcPathogenModules.MVP.size()];
        for(String id:ids) levels[CbcGcPathogenModules.indexOf(id)]=1;
        return levels;
    }
    private static ItemStack module(String id) {
        return CbcGcModuleItem.create(new CbcGcModuleData(id,1,ResourceLocation.withDefaultNamespace("spider"),false,1));
    }
    private record Fixture(CbcGcBioWorkbenchBlockEntity be,ServerPlayer player) { }
    private static Fixture fixture(GameTestHelper h) {
        var at=new BlockPos(4,1,4); h.setBlock(at,CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be=(CbcGcBioWorkbenchBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(at));
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"chassis-test"));
        player.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        var body=chassis(CbcGcModItems.GENOME_SSRNA_RT.get(),CbcGcModItems.CAPSID_BRICK.get(),CbcGcModItems.ENVELOPE_LIPID.get(),CbcGcModItems.SURFACE_CLASSIC.get());
        for(int i=0;i<4;i++) be.setItem(i,body[i]);
        be.setItem(8,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        CbcGcBioTubeGameTests.supplyArms(be);
        be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),12));
        be.setItem(10,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),12));
        return new Fixture(be,player);
    }
    private static boolean install(Fixture f,String id) {
        f.player.getInventory().setItem(9,module(id));
        return f.be.installModule(f.player,CbcGcPathogenModules.indexOf(id));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allTwentyChassisItemsHaveRecipesAndCorrectSlots(GameTestHelper h) {
        int[] counts=new int[4];
        for(var item:BuiltInRegistries.ITEM) if(item instanceof CbcGcChassisItem part) {
            counts[part.getSlotType().ordinal()]++;
            var id=BuiltInRegistries.ITEM.getKey(item);
            var recipe=h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","bio/"+id.getPath()));
            h.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(h.getLevel().registryAccess()).is(item),"physical chassis has an obtainable matching recipe: "+id);
            h.assertTrue(h.getLevel().getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath("cbc_gc","recipes/bio/"+id.getPath()))!=null,
                    "recipe-book entry loads for every chassis part");
            var inputs=new ArrayList<ItemStack>(Collections.nCopies(9,ItemStack.EMPTY));
            int index=0;
            for(var ingredient:recipe.orElseThrow().value().getIngredients()) inputs.set(index++,ingredient.getItems()[0].copyWithCount(1));
            var selected=h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                    net.minecraft.world.item.crafting.CraftingInput.of(3,3,inputs),h.getLevel());
            h.assertTrue(selected.isPresent() && selected.get().value().getResultItem(h.getLevel().registryAccess()).is(item),"normal recipe selection is unambiguous for "+id);
            h.assertValueEqual(new ItemStack(item).getMaxStackSize(),1,"one physical chassis per stack");
        }
        h.assertTrue(Arrays.equals(counts,new int[]{6,6,4,4}),"full catalogue is six genomes, six capsids, four envelopes and four surfaces");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void newGenomesUseSpecificationModifiers(GameTestHelper h) {
        var type=CbcGcChassisItem.SlotType.GENOME;
        var ss=CbcGcChassisModifiers.of(type,"ssdna");
        h.assertTrue(ss.threshold()==-2 && ss.immune()==40 && ss.environment()==-15 && ss.replication()==1.3,"ssDNA numeric modifiers");
        var ds=CbcGcChassisModifiers.of(type,"dsrna");
        h.assertTrue(ds.environment()==25 && ds.mutation()==1.3 && CbcGcChassisModifiers.compatibilityDelta(type,"dsrna")==-2,"dsRNA numeric modifiers and delta L");
        var minus=CbcGcChassisModifiers.of(type,"ssrna_minus");
        h.assertTrue(minus.threshold()==-1 && minus.immune()==45 && minus.environment()==20 && Math.abs(minus.mutation()-1.08)<.0001,"minus RNA mutation is forty percent below plus RNA");
        var plus=CbcGcChassisModifiers.of(type,"ssrna_plus");
        h.assertTrue(plus.incubation()==0 && plus.environment()==20,"plus RNA restores original fast-start and stability modifiers");
        var rt=CbcGcChassisModifiers.of(type,"ssrna_rt");
        h.assertTrue(rt.threshold()==-3 && rt.incubation()==2 && rt.environment()==50,"retro preserves original numeric modifiers plus its separate hard nerf");
        var large=chassis(CbcGcModItems.GENOME_DSDNA.get(),CbcGcModItems.CAPSID_BRICK.get(),CbcGcModItems.ENVELOPE_LIPID.get(),CbcGcModItems.SURFACE_CLASSIC.get());
        h.assertValueEqual(CbcGcPathogenStats.calculate(large,levels("cough")).moduleThreshold(),13,"dsDNA and brick slot bonuses are not truncated by the old MVP limit twelve");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void retroInstallationEnforcesThreeTotalAndBloodOnly(GameTestHelper h) {
        var f=fixture(h);
        for(String route:List.of("air_transmission","contact_transmission","object_transmission","water_transmission")) {
            h.assertFalse(install(f,route),"retro refuses foreign route "+route);
            h.assertTrue(CbcGcModuleItem.data(f.player.getInventory().getItem(9))!=null,"rejected module stays in player inventory");
        }
        h.assertTrue(install(f,"blood_transmission") && install(f,"cough") && install(f,"fatigue"),"blood route plus two other modules fit");
        h.assertFalse(install(f,"blindness"),"fourth module rejected even with brick capsid bonus");
        h.assertValueEqual(f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_THRESHOLD),3,"retro threshold cannot be raised by chassis bonuses");
        h.assertValueEqual(f.be.getData().get(CbcGcBioWorkbenchBlockEntity.DATA_HARD_LIMIT),3,"server exposes hard cap three");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void retroAssemblyRevalidatesChangedChassisAndNeverChargesInvalidInputs(GameTestHelper h) {
        var f=fixture(h);
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+CbcGcPathogenModules.indexOf("air_transmission"),module("air_transmission"));
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"direct inventory/changed-chassis path cannot bypass route validation");
        h.assertValueEqual(f.be.getItem(9).getCount(),12,"invalid route spends no amino kits");
        h.assertValueEqual(f.be.getItem(10).getCount(),12,"invalid route spends no nucleotides");
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+CbcGcPathogenModules.indexOf("air_transmission"),ItemStack.EMPTY);
        h.assertTrue(install(f,"cough"),"symptom can be inserted before route");
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"retro assembly requires its physical blood route module");
        h.assertTrue(install(f,"blood_transmission"),"physical blood route installs");
        f.be.startCreate(f.player);
        h.assertTrue(f.be.isCrafting(),"valid retro strain can be assembled");
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess()); saved.putBoolean("PlannedSuccess",true);
        f.be.loadWithComponents(saved,h.getLevel().registryAccess()); f.be.setSpeed(256);
        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.CRAFT_TICKS;i++) CbcGcBioWorkbenchBlockEntity.serverTick(h.getLevel(),f.be.getBlockPos(),f.be.getBlockState(),f.be);
        String config=f.be.getItem(4).get(CbcGcModDataComponents.PATHOGEN_CONFIG.get());
        h.assertTrue(config!=null && config.contains("ssrna_rt") && config.contains("blood_transmission:1"),"completed sample preserves restricted chassis and route");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void bulletDoubleLockAndLipidRestrictionsAreServerCalculated(GameTestHelper h) {
        var body=chassis(CbcGcModItems.GENOME_DSDNA.get(),CbcGcModItems.CAPSID_BULLET.get(),CbcGcModItems.ENVELOPE_NAKED.get(),CbcGcModItems.SURFACE_CLASSIC.get());
        h.assertTrue(CbcGcPathogenStats.calculate(body,levels("cough")).validationError()==CbcGcChassisRules.Error.BULLET_LIPID,"bullet requires lipid");
        body[2]=new ItemStack(CbcGcModItems.ENVELOPE_LIPID.get()); body[3]=new ItemStack(CbcGcModItems.SURFACE_DOUBLE_LOCK.get());
        for(String route:List.of("air_transmission","contact_transmission","water_transmission","blood_transmission"))
            h.assertTrue(CbcGcPathogenStats.calculate(body,levels(route)).validationError()==CbcGcChassisRules.Error.NONE,"one eligible double-lock route works");
        h.assertTrue(CbcGcPathogenStats.calculate(body,levels("air_transmission","blood_transmission")).craftChance()==0,"two routes invalidate double lock");
        h.assertTrue(CbcGcPathogenStats.calculate(body,levels("object_transmission")).craftChance()==0,"object route not eligible for double lock");
        body[3]=new ItemStack(CbcGcModItems.SURFACE_CLASSIC.get());
        var levels=levels("object_transmission"); levels[CbcGcPathogenModules.indexOf("object_transmission")]=4;
        h.assertTrue(CbcGcPathogenStats.calculate(body,levels).validationError()==CbcGcChassisRules.Error.LIPID_OBJECT_LEVEL,"lipid IV-V object restriction");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void helicalOverflowAndPhasePreviewsFollowSpecification(GameTestHelper h) {
        var body=chassis(CbcGcModItems.GENOME_DSRNA.get(),CbcGcModItems.CAPSID_HELICAL.get(),CbcGcModItems.ENVELOPE_LIPID.get(),CbcGcModItems.SURFACE_CLASSIC.get());
        var stats=CbcGcPathogenStats.calculate(body,levels("cough","fever","fatigue","nausea","bleeding","blindness","uv_resistance","antiseptic_resistance"));
        h.assertValueEqual(stats.moduleThreshold(),5,"helical does not invent three bonus slots");
        h.assertValueEqual(stats.overCapPenalty(),22,"cumulative 6+14+24 overflow is halved");
        h.assertValueEqual(stats.immuneStealth(),55,"three excess modules remove thirty immune stealth");
        body[1]=new ItemStack(CbcGcModItems.CAPSID_CONICAL.get());
        h.assertValueEqual(CbcGcPathogenStats.calculate(body,levels("cough")).incubationEnvironmentStability(),95,"conical special incubation preview");
        body[0]=new ItemStack(CbcGcModItems.GENOME_SSRNA_RT.get());
        var retro=CbcGcPathogenStats.calculate(body,levels("blood_transmission"));
        h.assertTrue(retro.entryEnvironmentStability()<=retro.environmentStability(),"retro entry and active-phase stability are distinct previews");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void all576ChassisCombinationsHaveBoundedStatsAndRetroCannotEscapeCap(GameTestHelper h) {
        var groups=new ArrayList<List<Item>>(); for(int i=0;i<4;i++) groups.add(new ArrayList<>());
        for(var item:BuiltInRegistries.ITEM) if(item instanceof CbcGcChassisItem part) groups.get(part.getSlotType().ordinal()).add(item);
        int checked=0;
        for(var genome:groups.get(0)) for(var capsid:groups.get(1)) for(var envelope:groups.get(2)) for(var surface:groups.get(3)) {
            var body=chassis(genome,capsid,envelope,surface);
            boolean retro=genome==CbcGcModItems.GENOME_SSRNA_RT.get();
            var stats=CbcGcPathogenStats.calculate(body,levels(retro?"blood_transmission":"air_transmission","cough"));
            h.assertTrue(stats.environmentStability()>=0 && stats.environmentStability()<=90
                    && stats.immuneStealth()>=0 && stats.immuneStealth()<=90
                    && stats.drugResistance()>=0 && stats.drugResistance()<=90
                    && stats.incubationMinutes()>=2 && stats.mutationPerHour()>=0 && stats.mutationPerHour()<=1.75,
                    "all combinations preserve stat limits");
            if(retro) {
                h.assertTrue(stats.hardModuleLimit()==3 && stats.moduleThreshold()>=1 && stats.moduleThreshold()<=3,"no retro component combination raises hard cap; soft penalties remain active");
                if(envelope==CbcGcModItems.ENVELOPE_DOUBLE_LAYER.get() && capsid!=CbcGcModItems.CAPSID_BRICK.get())
                    h.assertValueEqual(stats.moduleThreshold(),1,"double layer still reduces retro soft threshold without changing the hard cap");
            }
            boolean incompatible=capsid==CbcGcModItems.CAPSID_BULLET.get() && envelope!=CbcGcModItems.ENVELOPE_LIPID.get();
            h.assertTrue((stats.validationError()!=CbcGcChassisRules.Error.NONE)==incompatible,"only the specified bullet/lipid mismatch invalidates this two-module fixture");
            checked++;
        }
        h.assertValueEqual(checked,576,"full six by six by four by four catalogue checked");
        h.succeed();
    }
}
