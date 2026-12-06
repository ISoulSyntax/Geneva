package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBloodAnalyzerBlockEntity;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.menu.CbcGcBloodAnalyzerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcBloodAnalyzerGameTests {
    private record Fixture(CbcGcBloodAnalyzerBlockEntity be,ServerPlayer player,CbcGcBloodAnalyzerMenu menu) { }
    private static ItemStack blood(String type) {
        var stack=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        stack.set(CbcGcModDataComponents.BLOOD_SAMPLE.get(),new CbcGcBloodSample(ResourceLocation.parse(type),java.util.UUID.randomUUID(),"Donor",0xA03030,0));
        stack.set(DataComponents.MAX_STACK_SIZE,1); return stack;
    }
    private static Fixture fixture(GameTestHelper h) {
        var pos=new BlockPos(4,1,4); h.setBlock(pos,CbcGcModBlocks.BLOOD_ANALYZER.get().defaultBlockState());
        var be=(CbcGcBloodAnalyzerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"blood-analyzer"));
        player.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        var menu=new CbcGcBloodAnalyzerMenu(1,player.getInventory(),be); player.containerMenu=menu;
        be.setItem(0,blood("minecraft:cow"));
        be.setItem(1,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),8));
        return new Fixture(be,player,menu);
    }
    private static void finish(CbcGcBloodAnalyzerBlockEntity be) {
        be.setSpeed(32);
        for(int i=0;i<CbcGcBioConfig.analysisTicks()+1;i++) be.serverTick();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analysisReturnsOneModuleAndOriginalEmptyTube(GameTestHelper h) {
        var f=fixture(h);
        f.be.getItem(0).set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("My tube"));
        h.assertTrue(f.menu.clickMenuButton(f.player,0),"valid server analysis starts");
        h.assertValueEqual(f.be.getItem(1).getCount(),7,"provisional cost paid once");
        h.assertFalse(f.menu.clickMenuButton(f.player,0),"repeat packet cannot pay twice");
        finish(f.be);
        var module=CbcGcModuleItem.data(f.be.getItem(2));
        h.assertTrue(module!=null && module.sourceMob().toString().equals("minecraft:cow"),"exactly one valid module has correct provenance");
        h.assertValueEqual(f.be.getItem(2).getCount(),1,"one sample gives one module");
        var syringe=f.be.getItem(3);
        h.assertTrue(syringe.is(CbcGcModItems.TEST_TUBE.get()) && CbcGcTubePathogens.blood(syringe)==null,"blood removed and original tube returned");
        h.assertValueEqual(syringe.getMaxStackSize(),1,"empty returned equipment remains single");
        h.assertTrue(syringe.getHoverName().getString().equals("My tube"),"original tube metadata retained");
        h.assertTrue(f.be.getItem(0).isEmpty(),"original sample consumed once");
        f.be.removeItem(2,1); f.be.removeItem(3,1); finish(f.be);
        h.assertTrue(f.be.getItem(2).isEmpty() && f.be.getItem(3).isEmpty(),"finished analysis cannot duplicate outputs");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analysisRemovesContentsButDoesNotSterilizeDirtyTube(GameTestHelper h) {
        var f=fixture(h);
        var trace=new CbcGcBioTrace(java.util.UUID.randomUUID(),"chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=blood_transmission:3",Long.MAX_VALUE);
        f.be.getItem(0).set(CbcGcModDataComponents.TUBE_RESIDUE,java.util.List.of(trace));
        f.be.getItem(0).set(CbcGcModDataComponents.TUBE_CONTENTS,java.util.List.of(trace));
        h.assertTrue(f.be.start(f.player),"contaminated animal sample can be analyzed");finish(f.be);
        var syringe=f.be.getItem(3);
        h.assertFalse(CbcGcTubePathogens.filled(syringe),"analysis consumes blood and pathogen contents");
        h.assertTrue(CbcGcTubePathogens.residue(syringe).equals(java.util.List.of(trace)),"actual powered analyzer leaves tube residue intact");
        h.assertValueEqual(syringe.getMaxStackSize(),1,"analyzer cannot turn dirty syringe into a clean stack");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analyzerRejectsEvenFilledSyringesAndAcceptsOnlyBloodTubes(GameTestHelper h) {
        var f=fixture(h);var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());syringe.set(CbcGcModDataComponents.BLOOD_SAMPLE,CbcGcSyringeItem.sample(f.be.getItem(0)));
        f.be.setItem(0,syringe);
        h.assertFalse(f.menu.getSlot(0).mayPlace(syringe),"menu rejects filled blood syringe");
        h.assertFalse(f.be.canPlaceItem(0,syringe),"automation cannot insert syringe as new analysis input");
        h.assertFalse(f.be.start(f.player),"server start rejects syringe even if directly placed by old save/API");
        h.assertValueEqual(f.be.getItem(1).getCount(),8,"rejection does not charge kits");
        var tube=blood("minecraft:cow");f.be.setItem(0,tube);
        h.assertTrue(f.menu.getSlot(0).mayPlace(tube) && f.be.canPlaceItem(0,tube),"blood tube accepted by menu and automation");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void pathogenTubeCannotPretendToBeDonorBloodForModuleLoot(GameTestHelper h) {
        var f=fixture(h);var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        var trace=new CbcGcBioTrace(java.util.UUID.randomUUID(),"chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=blood_transmission:3",Long.MAX_VALUE);
        tube.set(CbcGcModDataComponents.TUBE_CONTENTS,java.util.List.of(trace));tube.set(CbcGcModDataComponents.TUBE_RESIDUE,java.util.List.of(trace));f.be.setItem(0,tube);
        h.assertFalse(f.be.start(f.player),"strain/residue is not actual donor provenance");h.assertValueEqual(f.be.getItem(1).getCount(),8,"no cost for wrong sample");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void alreadyPaidOldSyringeOperationCompletesOnceWithoutFreeContainerConversion(GameTestHelper h) {
        var f=fixture(h);h.assertTrue(f.be.start(f.player),"create a persisted paid operation");
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());var legacy=new ItemStack(CbcGcModItems.SYRINGE.get());legacy.set(CbcGcModDataComponents.BLOOD_SAMPLE,CbcGcSyringeItem.sample(f.be.getItem(0)));
        var entries=saved.getList("Items",net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int n=0;n<entries.size();n++)if(entries.getCompound(n).getByte("Slot")==0) {
            var encoded=(net.minecraft.nbt.CompoundTag)legacy.save(h.getLevel().registryAccess());encoded.putByte("Slot",(byte)0);entries.set(n,encoded);
        }
        f.be.loadWithComponents(saved,h.getLevel().registryAccess());finish(f.be);
        h.assertTrue(f.be.getItem(3).is(CbcGcModItems.SYRINGE) && !CbcGcSyringePathogens.filled(f.be.getItem(3)),"old in-progress operation returns original emptied syringe, not a free tube");
        h.assertTrue(CbcGcModuleItem.data(f.be.getItem(2))!=null,"paid old result not lost");h.assertValueEqual(f.be.getItem(1).getCount(),7,"migration does not recharge/refund kits");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void playerAndUnsupportedBloodAreNeverConsumed(GameTestHelper h) {
        var f=fixture(h);
        for(String source:java.util.List.of("minecraft:player","minecraft:ender_dragon")) {
            f.be.setItem(0,blood(source));
            h.assertFalse(f.be.start(f.player),"player/unsupported blood cannot yield a module");
            h.assertValueEqual(f.be.getItem(1).getCount(),8,"rejection spends no kits");
            h.assertTrue(CbcGcSyringeItem.sample(f.be.getItem(0))!=null,"rejection keeps the blood and syringe");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analysisPreflightChecksBothOutputsAndAllInputs(GameTestHelper h) {
        var f=fixture(h);
        var recipe=h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","blood_analyzer"));
        h.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(h.getLevel().registryAccess()).is(CbcGcModItems.BLOOD_ANALYZER.get()),
                "analyzer recipe loads with actual registered ingredients and result");
        for(int output=2;output<4;output++) {
            f.be.setItem(output,new ItemStack(Items.STONE));
            h.assertFalse(f.be.start(f.player),"occupied output rejects analysis");
            h.assertValueEqual(f.be.getItem(1).getCount(),8,"output rejection spends nothing");
            f.be.setItem(output,ItemStack.EMPTY);
        }
        f.be.setItem(1,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),8));
        h.assertFalse(f.be.start(f.player),"wrong kit kind rejected");
        f.be.setItem(1,ItemStack.EMPTY);
        h.assertFalse(f.be.start(f.player),"missing kits rejected");
        h.assertTrue(CbcGcSyringeItem.sample(f.be.getItem(0))!=null,"sample stays after every failed preflight");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analysisFreezesItsRollAndPausesAcrossSaveReload(GameTestHelper h) {
        var f=fixture(h); h.assertTrue(f.be.start(f.player),"analysis starts");
        f.be.setSpeed(0); for(int i=0;i<10;i++) f.be.serverTick();
        h.assertValueEqual(f.be.data.get(0),0,"no kinetic power means no progress");
        h.assertTrue(f.be.removeItem(0,1).isEmpty(),"active sample cannot be extracted");
        h.assertFalse(f.menu.getSlot(0).mayPickup(f.player),"active menu slot is locked");
        f.be.setSpeed(32); f.be.serverTick();
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        var planned=ItemStack.parseOptional(h.getLevel().registryAccess(),saved.getCompound("PendingModule"));
        f.be.loadWithComponents(saved,h.getLevel().registryAccess());
        h.assertTrue(f.be.working() && f.be.data.get(0)==1,"saved running state restored");
        finish(f.be);
        h.assertTrue(ItemStack.isSameItemSameComponents(planned,f.be.getItem(2)),"reload preserves exact selected type and level");
        h.assertValueEqual(f.be.getItem(1).getCount(),7,"reload never pays again");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void poolsUseSeparateWeightedLevelRollAndNeverPlayerSources(GameTestHelper h) {
        var random=net.minecraft.util.RandomSource.create(71); int[] levels=new int[5];
        for(int i=0;i<10000;i++) {
            var data=CbcGcBloodModulePools.roll(ResourceLocation.withDefaultNamespace("cow"),CbcGcBioQuality.BASIC,random);
            h.assertTrue(data!=null,"supported cow pool still returns a module");
            var symptom=CbcGcSymptomModules.find(data.moduleId());
            h.assertTrue(symptom!=null ? symptom.severity()==CbcGcSymptomModules.Severity.LIGHT
                    : java.util.Set.of("persistence","livestock_transmission").contains(data.moduleId()),
                    "basic analysis draws global light symptoms or the cow's existing non-symptom loot");
            levels[data.level()-1]++;
        }
        int[] expected={5000,2800,1400,600,200};
        for(int i=0;i<5;i++) h.assertTrue(Math.abs(levels[i]-expected[i])<220,"seeded level distribution follows configured weights");
        for(var quality:CbcGcBioQuality.values())
            h.assertTrue(CbcGcBloodModulePools.roll(ResourceLocation.withDefaultNamespace("player"),quality,random)==null,"player hard exclusion precedes loot config");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analyzerMenuRestrictsSlotsAndStaleRequests(GameTestHelper h) {
        var f=fixture(h);
        h.assertFalse(f.menu.getSlot(2).mayPlace(new ItemStack(Items.STONE)),"module output rejects insertion");
        h.assertFalse(f.menu.getSlot(3).mayPlace(new ItemStack(CbcGcModItems.SYRINGE.get())),"syringe output rejects insertion");
        h.assertFalse(f.menu.getSlot(0).mayPlace(new ItemStack(CbcGcModItems.SYRINGE.get())),"input requires blood");
        h.assertFalse(f.menu.getSlot(1).mayPlace(new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get())),"amino kits do not pay analysis");
        f.player.containerMenu=f.player.inventoryMenu;
        h.assertFalse(f.menu.clickMenuButton(f.player,0),"stale closed-menu request rejected");
        h.assertFalse(f.be.working(),"stale request cannot start analysis");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analyzerRecipeAndMiningTagAreRegistered(GameTestHelper h) {
        h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","blood_analyzer")).isPresent(),"real recipe ingredients resolve");
        h.assertTrue(CbcGcModBlocks.BLOOD_ANALYZER.get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),"analyzer can be mined with pickaxe");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void analyzerRecipeAndBreakDuringAnalysisKeepOnlyRealInputs(GameTestHelper h) {
        var f=fixture(h);
        var recipe=h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","blood_analyzer"));
        h.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(h.getLevel().registryAccess()).is(CbcGcModItems.BLOOD_ANALYZER.get()),"registered ingredients produce analyzer");
        h.assertTrue(f.be.start(f.player),"fixture analysis starts");
        h.getLevel().destroyBlock(f.be.getBlockPos(),false);
        var drops=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(f.be.getBlockPos()).inflate(3));
        int bloodCount=0,kits=0,modules=0;
        for(var drop:drops) {
            var stack=drop.getItem();
            if(stack.is(CbcGcModItems.TEST_TUBE.get()) && CbcGcTubePathogens.blood(stack)!=null) bloodCount+=stack.getCount();
            if(stack.is(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get())) kits+=stack.getCount();
            if(stack.is(CbcGcModItems.PATHOGEN_MODULE.get())) modules+=stack.getCount();
        }
        h.assertValueEqual(bloodCount,1,"breaking active machine returns real sample once");
        h.assertValueEqual(kits,7,"spent analysis kit is not refunded on breaking");
        h.assertValueEqual(modules,0,"unfinished future result never becomes free loot");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void clientSlotMirrorAcceptsUpdatesWhileMachineIsLocked(GameTestHelper h) {
        var f=fixture(h);
        h.assertTrue(f.be.start(f.player),"server operation locks the real inventory");
        var client=CbcGcBloodAnalyzerMenu.inventoryForSide(f.be,true);
        h.assertTrue(client!=f.be,"client menu has an independent slot mirror");
        h.assertTrue(CbcGcBloodAnalyzerMenu.inventoryForSide(f.be,false)==f.be,"server menu still owns real machine inventory");
        client.setItem(0,f.be.getItem(0).copy());
        h.assertFalse(client.getItem(0).isEmpty(),"incoming slot packet applies despite active machine lock");
        client.setItem(0,ItemStack.EMPTY);
        h.assertTrue(client.getItem(0).isEmpty(),"authoritative clear packet is not rejected by operation lock");
        h.assertFalse(f.be.getItem(0).isEmpty(),"client slot updates cannot mutate server sample");
        h.assertTrue(f.be.removeItem(0,1).isEmpty(),"server extraction lock remains intact");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void menuBroadcastClearsSampleAndPopulatesBothOutputMirrors(GameTestHelper h) {
        var f=fixture(h);
        var client=CbcGcBloodAnalyzerMenu.inventoryForSide(f.be,true);
        var second=CbcGcBloodAnalyzerMenu.inventoryForSide(f.be,true);
        var clientData=new net.minecraft.world.inventory.SimpleContainerData(4);
        f.menu.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
            @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack) {
                if(slot<4) { client.setItem(slot,stack.copy()); second.setItem(slot,stack.copy()); }
            }
            @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int index,int value) {
                clientData.set(index,value);
            }
        });
        f.menu.broadcastChanges();
        h.assertFalse(client.getItem(0).isEmpty(),"initial sample is displayed");
        h.assertTrue(f.be.start(f.player),"analysis starts");
        f.menu.broadcastChanges();
        h.assertValueEqual(clientData.get(2),1,"client sees active operation");
        finish(f.be); f.menu.broadcastChanges();
        for(var mirror:java.util.List.of(client,second)) {
            h.assertTrue(mirror.getItem(0).isEmpty(),"finished input disappears from every client mirror");
            h.assertTrue(CbcGcModuleItem.data(mirror.getItem(2))!=null,"module icon has a real output stack");
            h.assertTrue(mirror.getItem(3).is(CbcGcModItems.TEST_TUBE.get()) && CbcGcTubePathogens.blood(mirror.getItem(3))==null,
                    "empty tube icon has a real output stack");
        }
        h.assertValueEqual(clientData.get(2),0,"client unlocks after completion");
        h.assertValueEqual(clientData.get(0),clientData.get(1),"displayed progress ends at total");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void nucleotideTiersGateAllSymptomsIncludingOldMobPoolEntries(GameTestHelper h) {
        var random=net.minecraft.util.RandomSource.create(20261122);
        for(var quality:CbcGcBioQuality.values()) {
            // Spider/enderman mobPools still contain old heavy bleeding/blindness entries.
            for(String source:java.util.List.of("cow","spider","cave_spider","enderman")) {
                for(int i=0;i<2000;i++) {
                    var result=CbcGcBloodModulePools.roll(ResourceLocation.withDefaultNamespace(source),quality,random);
                    h.assertTrue(result!=null,"configured supported blood gives one valid module");
                    h.assertTrue(result.sourceMob().equals(ResourceLocation.withDefaultNamespace(source)),"real blood provenance retained");
                    var symptom=CbcGcSymptomModules.find(result.moduleId());
                    if(symptom!=null) h.assertTrue(symptom.severity().nucleotideTier()<=quality.ordinal()+1,
                            "old configured symptom entries cannot bypass the actual nucleotide tier");
                }
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void severityGroupsAreWeightedBeforeUniformSymptomsAndLevelRollIsSeparate(GameTestHelper h) {
        var random=net.minecraft.util.RandomSource.create(441);
        var seen=new java.util.HashSet<String>();
        var weights=CbcGcBioConfig.symptomSeverityWeights();
        for(var quality:CbcGcBioQuality.values()) {
            int groups=quality.ordinal()+1, symptoms=0,others=0;
            int[] counts=new int[3];
            int[] levels=new int[5];
            for(int i=0;i<20000;i++) {
                var result=CbcGcBloodModulePools.roll(ResourceLocation.withDefaultNamespace("cow"),quality,random);
                h.assertTrue(result!=null,"roll valid");
                levels[result.level()-1]++;
                var symptom=CbcGcSymptomModules.find(result.moduleId());
                if(symptom==null) {
                    others++;
                    h.assertTrue(java.util.Set.of("persistence","livestock_transmission").contains(result.moduleId()),"non-symptom cow loot stays in its configured pool");
                } else {
                    symptoms++; counts[symptom.severity().ordinal()]++;
                    if(quality==CbcGcBioQuality.PRECISION) seen.add(symptom.id());
                }
            }
            h.assertTrue(Math.abs(symptoms-20000*CbcGcBioConfig.symptomChancePercent()/100.0)<400,
                    "configured symptom-vs-other chance is independent of nucleotide quality");
            if(CbcGcBioConfig.symptomChancePercent()<100) h.assertTrue(others>0,"other modules remain obtainable");
            int sum=0; for(int i=0;i<groups;i++) sum+=weights.get(i);
            for(int i=0;i<3;i++) {
                if(i>=groups) h.assertValueEqual(counts[i],0,"locked severity never appears");
                else h.assertTrue(Math.abs(counts[i]-symptoms*weights.get(i)/(double)sum)<350,
                        "group weights are not multiplied by the number of symptoms in each group");
            }
            for(int i=1;i<groups;i++) h.assertTrue(counts[i-1]>counts[i],"light more common than medium, medium more common than heavy");
            for(int i=0;i<5;i++) h.assertTrue(levels[i]>0,"module level I-V is a separate roll, not capped at the kit tier");
        }
        h.assertValueEqual(seen.size(),23,"all 23 symptoms reachable from supported blood with tier-III nucleotides");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void everyNucleotideTierFreezesResultAndPaysOnceAcrossReload(GameTestHelper h) {
        var f=fixture(h);
        var kits=java.util.List.of(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),
                CbcGcModItems.PURIFIED_NUCLEOTIDE_KIT.get(),CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get());
        for(int tier=0;tier<kits.size();tier++) {
            f.be.setItem(0,blood("minecraft:spider"));
            f.be.setItem(1,new ItemStack(kits.get(tier),8));
            h.assertTrue(f.menu.clickMenuButton(f.player,0),"real analyzer starts with each nucleotide quality");
            int paid=f.be.getItem(1).getCount();
            h.assertValueEqual(paid,8-CbcGcBioConfig.analysisCost(),"analysis cost paid once");
            h.assertFalse(f.menu.clickMenuButton(f.player,0),"repeated start cannot reroll or pay again");
            f.be.setItem(1,new ItemStack(kits.get((tier+1)%3),8));
            h.assertTrue(f.be.getItem(1).is(kits.get(tier)),"active kit cannot be swapped to change severity");
            var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
            var planned=ItemStack.parseOptional(h.getLevel().registryAccess(),saved.getCompound("PendingModule"));
            var module=CbcGcModuleItem.data(planned);
            h.assertTrue(module!=null,"exact future module frozen before completion");
            var symptom=CbcGcSymptomModules.find(module.moduleId());
            h.assertTrue(symptom==null || symptom.severity().nucleotideTier()<=tier+1,"real analyzer passes actual kit quality to loot roll");
            for(int reload=0;reload<3;reload++) {
                f.be.loadWithComponents(saved,h.getLevel().registryAccess());
                saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
            }
            finish(f.be);
            h.assertTrue(ItemStack.isSameItemSameComponents(planned,f.be.getItem(2)),"reload cannot reroll severity, type, level or origin");
            h.assertValueEqual(f.be.getItem(1).getCount(),paid,"completion and reload never charge again");
            h.assertTrue(CbcGcSyringeItem.sample(f.be.getItem(3))==null,"original syringe returned empty");
            f.be.removeItem(2,1); f.be.removeItem(3,1); finish(f.be);
            h.assertTrue(f.be.getItem(2).isEmpty() && f.be.getItem(3).isEmpty(),"no duplicate outputs after completion");
        }
        h.succeed();
    }
}
