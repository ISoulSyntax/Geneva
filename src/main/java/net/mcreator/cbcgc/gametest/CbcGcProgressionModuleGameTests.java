package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcProgressionModuleGameTests {
    private record Fixture(CbcGcBioWorkbenchBlockEntity be, ServerPlayer player, CbcGcBioWorkbenchMenu menu) { }
    private static int[] levels(String id, int level) {
        int[] result = new int[CbcGcPathogenModules.MVP.size()];
        result[CbcGcPathogenModules.indexOf(id)] = level;
        return result;
    }
    private static ItemStack module(String id, int level) {
        return CbcGcModuleItem.create(new CbcGcModuleData(id, level, ResourceLocation.withDefaultNamespace("cow"), false, 1));
    }
    private static ItemStack[] chassis() {
        return new ItemStack[]{new ItemStack(CbcGcModItems.GENOME_DSDNA.get()), new ItemStack(CbcGcModItems.CAPSID_BRICK.get()),
                new ItemStack(CbcGcModItems.ENVELOPE_NAKED.get()), new ItemStack(CbcGcModItems.SURFACE_CLASSIC.get())};
    }
    private static Fixture fixture(GameTestHelper h) {
        var pos = new BlockPos(4, 1, 4);
        h.setBlock(pos, CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be = (CbcGcBioWorkbenchBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "progression-items"));
        player.setPos(be.getBlockPos().getX()+.5, be.getBlockPos().getY()+1, be.getBlockPos().getZ()+.5);
        var menu = new CbcGcBioWorkbenchMenu(1, player.getInventory(), be); player.containerMenu = menu;
        var body = chassis(); for (int i=0;i<4;i++) be.setItem(i,body[i]);
        be.setItem(8,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        CbcGcBioTubeGameTests.supplyArms(be);
        be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),16));
        be.setItem(10,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),16));
        return new Fixture(be,player,menu);
    }
    private static void complete(GameTestHelper h, CbcGcBioWorkbenchBlockEntity be) {
        be.setSpeed(256);
        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.CRAFT_TICKS;i++)
            CbcGcBioWorkbenchBlockEntity.serverTick(h.getLevel(),be.getBlockPos(),be.getBlockState(),be);
    }
    private static void near(GameTestHelper h,double actual,double expected,String message) {
        h.assertTrue(Math.abs(actual-expected)<.000001,message+": "+actual+" vs "+expected);
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void allThirteenModulesHavePhysicalLevelsAndNoRecipesOrRemovedIds(GameTestHelper h) {
        h.assertValueEqual(CbcGcPathogenModules.MVP.size(),48,"chemical resistance merged into existing antiseptic resistance");
        h.assertValueEqual(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE,60,"all physical slots allocated");
        h.assertTrue(CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+2*CbcGcPathogenModules.MVP.size()<=CbcGcBioWorkbenchMenu.BUTTON_UPGRADE_BASE,
                "transfer buttons cannot collide with upgrade buttons");
        for(int i=0;i<CbcGcProgressionModules.IDS.size();i++) {
            String id=CbcGcProgressionModules.IDS.get(i);
            int expected = i == 2 ? 4 : 35 + i - (i > 2 ? 1 : 0);
            h.assertValueEqual(CbcGcPathogenModules.indexOf(id),expected,"active catalogue and icon ordering after merge");
            for(int level=1;level<=5;level++) h.assertTrue(CbcGcModuleItem.data(module(id,level))!=null,"real module valid at each level");
            h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","bio/module_"+id)).isEmpty(),
                    "no crafting recipes reintroduced");
        }
        for(String excluded:List.of("temperature_resistance","radiation_resistance","antigenic_drift"))
            h.assertValueEqual(CbcGcPathogenModules.indexOf(excluded),-1,"excluded or deferred module not added");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void allNewModulesAreObtainableFromBloodAndKeepTheirSource(GameTestHelper h) {
        var random=net.minecraft.util.RandomSource.create(300);
        var seen=new HashSet<String>();
        for(String source:List.of("stray","drowned","witch","husk","spider","cave_spider","enderman","silverfish")) {
            var donor=ResourceLocation.withDefaultNamespace(source);
            for(int i=0;i<2000;i++) {
                var data=CbcGcBloodModulePools.roll(donor,CbcGcBioQuality.BASIC,random);
                h.assertTrue(data!=null && data.sourceMob().equals(donor),"analyzer gives valid real-source module");
                if(CbcGcProgressionModules.contains(data.moduleId())) seen.add(data.moduleId());
                var symptom=CbcGcSymptomModules.find(data.moduleId());
                h.assertTrue(symptom==null || symptom.severity()==CbcGcSymptomModules.Severity.LIGHT,"new loot cannot bypass symptom gates");
            }
        }
        h.assertValueEqual(seen.size(),13,"every added item obtainable without crafting or commands");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void approvedLevelCoefficientsAndPreviewStatsAreExact(GameTestHelper h) {
        var base=CbcGcPathogenStats.calculate(chassis(),new int[48]);
        for(int l=1;l<=5;l++) {
            near(h,CbcGcProgressionModules.calculate(levels("antiseptic_resistance",l)).antisepticSurvivalChance(),l*.02,"chemical disinfectant/antiseptic survival");
            var fire=CbcGcProgressionModules.calculate(levels("fire_resistance",l));
            near(h,fire.autoclaveSurvivalChance(),l*.01,"autoclave survival");
            near(h,fire.openFireSurvivalChance(),l*.01,"fire exposure survival");
            near(h,CbcGcProgressionModules.calculate(levels("filtration_resistance",l)).filterEfficiencyMultiplier(),1-(4+4*l)/100.0,"new filtration scale");
            var latency=CbcGcProgressionModules.calculate(levels("latency",l));
            h.assertTrue(latency.latencyMinutes()==5*l,"fixed latency phase minutes");
            near(h,CbcGcProgressionModules.calculate(levels("false_signature",l)).falseSignatureChance(),(5+5*l)/100.0,"false signature scale");
            h.assertTrue(CbcGcProgressionModules.calculate(levels("dormancy",l)).dormancyHours()==2*l,"real dormancy hours");
            var slow=CbcGcPathogenStats.calculate(chassis(),levels("slow_progression",l));
            h.assertValueEqual(slow.incubationMinutes(),base.incubationMinutes(),"slow progression does not change incubation");
            near(h,slow.diseaseDurationMultiplier(),1+.15*l,"slow progression shown in shared stats");
            near(h,CbcGcPathogenStats.calculate(chassis(),levels("instability",l)).mutationPerHour(),base.mutationPerHour()*(1+.15*l),"instability applied in stats");
            near(h,CbcGcPathogenStats.calculate(chassis(),levels("genome_stability",l)).mutationPerHour(),base.mutationPerHour()*(1-.15*l),"stability applied in stats");
        }
        near(h,CbcGcProgressionModules.calculate(new int[48]).filterEfficiencyMultiplier(),1,"missing module leaves filter intact");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void conflictsAreRejectedAtTransferAndAgainBeforeAssemblySpending(GameTestHelper h) {
        var f=fixture(h);
        int unstable=CbcGcPathogenModules.indexOf("instability"), stable=CbcGcPathogenModules.indexOf("genome_stability");
        f.player.getInventory().setItem(9,module("instability",1));
        h.assertTrue(f.be.installModule(f.player,unstable),"first mutation module installs");
        f.player.getInventory().setItem(9,module("genome_stability",1));
        h.assertFalse(f.be.installModule(f.player,stable),"opposite mutation module rejected");
        h.assertFalse(f.player.getInventory().getItem(9).isEmpty(),"rejected real module stays with player");
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+stable,module("genome_stability",1));
        f.be.startCreate(f.player);
        h.assertFalse(f.be.isCrafting(),"direct slot changes cannot bypass conflict check");
        h.assertValueEqual(f.be.getItem(9).getCount(),16,"invalid assembly spends no amino kits");
        h.assertValueEqual(f.be.getItem(10).getCount(),16,"invalid assembly spends no nucleotides");
        int[] pair=levels("latency",1); pair[CbcGcPathogenModules.indexOf("rapid_onset")]=1;
        h.assertTrue(CbcGcChassisRules.validate(chassis(),pair,false)==CbcGcChassisRules.Error.LATENCY_RAPID_ONSET,"latency conflicts with rapid onset");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void latePhysicalSlotSupportsButtonsUpgradeAndHighBitPersistence(GameTestHelper h) {
        var f=fixture(h);
        int last=CbcGcPathogenModules.indexOf("genome_stability");
        f.player.getInventory().setItem(9,module("genome_stability",1));
        h.assertTrue(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+last*2+1),"last transfer button installs real item");
        h.assertTrue(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_UPGRADE_BASE+last),"last upgrade request routes correctly");
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess()); saved.putBoolean("PlannedSuccess",true);
        f.be.loadWithComponents(saved,h.getLevel().registryAccess()); complete(h,f.be);
        h.assertValueEqual(f.be.getModuleLevel(last),2,"last slot upgraded to II");
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+15,module("blindness",1));
        f.be.startCreate(f.player);
        h.assertTrue(f.be.isCrafting(),"valid new module participates in assembly");
        saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess()); saved.putBoolean("PlannedSuccess",false);
        saved.putLong("PlannedLossMask",1L<<(4+last));
        for(int i=0;i<3;i++) { f.be.loadWithComponents(saved,h.getLevel().registryAccess()); saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess()); }
        h.assertTrue(saved.getLong("PlannedLossMask")==1L<<(4+last),"high loss bit survives multiple reloads");
        complete(h,f.be);
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+last).isEmpty(),"last-module loss applied");
        h.assertFalse(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+15).isEmpty(),"high bit must not wrap onto old blindness slot");
        for(int i=0;i<4;i++) h.assertFalse(f.be.getItem(i).isEmpty(),"high loss bit cannot destroy chassis");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void biomeProfilesLoadAndOnlyApprovedPenaltiesAreCompensated(GameTestHelper h) {
        var registry=h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        h.assertTrue(CbcGcBiomeEffects.profile(registry.getHolderOrThrow(Biomes.SNOWY_TAIGA))==CbcGcBiomeEffects.Profile.SNOWY,"snowy taiga uses cold profile only");
        h.assertTrue(CbcGcBiomeEffects.profile(registry.getHolderOrThrow(Biomes.TAIGA))==CbcGcBiomeEffects.Profile.COOL_TAIGA,"cool taiga profile");
        h.assertTrue(CbcGcBiomeEffects.profile(registry.getHolderOrThrow(Biomes.JUNGLE))==CbcGcBiomeEffects.Profile.JUNGLE,"jungle tag loaded");
        h.assertTrue(CbcGcBiomeEffects.profile(registry.getHolderOrThrow(Biomes.BADLANDS))==CbcGcBiomeEffects.Profile.ARID,"badlands are arid");
        h.assertTrue(CbcGcBiomeEffects.profile(registry.getHolderOrThrow(Biomes.PLAINS))==CbcGcBiomeEffects.Profile.NEUTRAL,"ordinary biome neutral");
        var cold=CbcGcBiomeEffects.calculate(CbcGcBiomeEffects.Profile.SNOWY,new int[48]);
        near(h,cold.environment(),.5,"cold -50 percent is multiplicative"); near(h,cold.hostImmuneResponse(),.8,"host immunity -20 percent");
        var adapted=CbcGcBiomeEffects.calculate(CbcGcBiomeEffects.Profile.SNOWY,levels("climate_adaptation",5));
        near(h,adapted.environment(),.875,"75 percent compensation leaves -12.5 percent cold penalty");
        near(h,adapted.hostImmuneResponse(),.8,"adaptation does not change host immune penalty");
        var jungle=CbcGcBiomeEffects.calculate(CbcGcBiomeEffects.Profile.JUNGLE,levels("climate_adaptation",5));
        near(h,jungle.dryingResistance(),.95,"jungle -20 becomes -5 percent"); near(h,jungle.transmission(),1.15,"jungle transmission bonus unchanged");
        near(h,CbcGcBiomeEffects.transmissionChance(.2,false,jungle),0,"biome cannot open missing route");
        near(h,CbcGcBiomeEffects.transmissionChance(.2,true,jungle),.23,"installed route receives biome multiplier");
        near(h,CbcGcBiomeEffects.calculate(CbcGcBiomeEffects.Profile.SWAMP,levels("climate_adaptation",5)).dryingResistance(),1.2,"positive humidity bonus not reduced");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void courseBlocksHeavySymptomsBeforeOneThirdAndRespectsLatencyDormancyAndRealCap(GameTestHelper h) {
        long minute=60_000, hour=60*minute;
        int[] zero=new int[48];
        h.assertTrue(CbcGcDiseaseCourse.evaluate(5*minute,10*minute,hour,0,false,zero).phase()==CbcGcDiseaseCourse.Phase.INCUBATION,"incubation blocks symptoms");
        h.assertTrue(CbcGcDiseaseCourse.evaluate(12*minute,10*minute,hour,0,false,levels("latency",1)).phase()==CbcGcDiseaseCourse.Phase.LATENT,"fixed post-incubation latency");
        var start=CbcGcDiseaseCourse.evaluate(15*minute,10*minute,hour,0,false,levels("latency",1));
        near(h,start.activeProgress(),0,"active progress starts after latency");
        h.assertTrue(start.symptomMultiplier(CbcGcSymptomModules.Severity.LIGHT)>start.symptomMultiplier(CbcGcSymptomModules.Severity.MEDIUM),"early course favors light symptoms");
        near(h,CbcGcDiseaseCourse.evaluate(10*minute+20*minute-1,10*minute,hour,0,false,zero)
                .symptomMultiplier(CbcGcSymptomModules.Severity.HEAVY),0,"heavy hard blocked before first third");
        var middle=CbcGcDiseaseCourse.evaluate(10*minute+30*minute,10*minute,hour,0,false,zero);
        var late=CbcGcDiseaseCourse.evaluate(10*minute+50*minute,10*minute,hour,0,false,zero);
        h.assertTrue(late.symptomMultiplier(CbcGcSymptomModules.Severity.HEAVY)>middle.symptomMultiplier(CbcGcSymptomModules.Severity.HEAVY),"heavy chance rises over active course");
        var resting=CbcGcDiseaseCourse.evaluate(40*minute,10*minute,hour,20*minute,true,zero);
        h.assertTrue(resting.phase()==CbcGcDiseaseCourse.Phase.DORMANT,"external dormant phase respected");
        for(var severity:CbcGcSymptomModules.Severity.values()) near(h,resting.symptomMultiplier(severity),0,"dormancy pauses symptoms");
        h.assertTrue(CbcGcDiseaseCourse.evaluate(50*minute,10*minute,hour,0,false,levels("slow_progression",5)).activeProgress()<late.activeProgress(),"slow progression stretches active stages");
        h.assertTrue(CbcGcDiseaseCourse.evaluate(CbcGcDiseaseCourse.MAX_MILLIS,10*minute,200*hour,100*hour,true,levels("slow_progression",5))
                .phase()==CbcGcDiseaseCourse.Phase.FINISHED,"real168h cap overrides slow progression and dormancy");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void livestockRouteComesFromHostilesAndRespectsChassisRules(GameTestHelper h) {
        int index=CbcGcPathogenModules.indexOf("livestock_transmission");
        h.assertValueEqual(index,47,"last active route follows merged catalogue");
        h.assertTrue(CbcGcPathogenModules.MVP.get(index).category()==CbcGcPathogenModules.Category.TRANSMISSION,"real route category, not a symptom");
        for(int level=1;level<=5;level++) h.assertTrue(CbcGcModuleItem.data(module("livestock_transmission",level))!=null,"five physical route levels valid");
        var random=net.minecraft.util.RandomSource.create(951);
        for(String source:List.of("zombie","husk","drowned")) {
            int found=0;
            for(int i=0;i<2000;i++) {
                var result=CbcGcBloodModulePools.roll(ResourceLocation.withDefaultNamespace(source),CbcGcBioQuality.BASIC,random);
                h.assertTrue(result!=null,"hostile donor supported");
                if(result.moduleId().equals("livestock_transmission")) {
                    found++;
                    h.assertTrue(result.sourceMob().equals(ResourceLocation.withDefaultNamespace(source)),"route preserves actual hostile donor");
                }
            }
            h.assertTrue(found>0,"route obtainable from "+source);
        }
        int[] route=levels("livestock_transmission",1);
        var body=chassis();
        h.assertTrue(CbcGcChassisRules.validate(body,route,true)==CbcGcChassisRules.Error.NONE,"ordinary chassis accepts livestock route");
        body[0]=new ItemStack(CbcGcModItems.GENOME_SSRNA_RT.get());
        h.assertTrue(CbcGcChassisRules.validate(body,route,true)==CbcGcChassisRules.Error.RETRO_ROUTE,"retro remains blood-only");
        body[0]=new ItemStack(CbcGcModItems.GENOME_DSDNA.get()); body[3]=new ItemStack(CbcGcModItems.SURFACE_DOUBLE_LOCK.get());
        h.assertTrue(CbcGcChassisRules.validate(body,route,true)==CbcGcChassisRules.Error.DOUBLE_LOCK_ROUTE,"double lock whitelist does not accidentally accept the new route");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","bio/module_livestock_transmission")).isEmpty(),"no route crafting recipe");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void livestockTransferUpgradeAndHighLossBitCannotCollideWithBloodRoute(GameTestHelper h) {
        var f=fixture(h);
        int index=CbcGcPathogenModules.indexOf("livestock_transmission");
        f.player.getInventory().setItem(9,module("livestock_transmission",1));
        h.assertTrue(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+index*2+1),"new route transfer button works");
        h.assertFalse(f.be.installModule(f.player,index),"repeated install cannot duplicate a route");
        h.assertTrue(f.menu.clickMenuButton(f.player,CbcGcBioWorkbenchMenu.BUTTON_UPGRADE_BASE+index),"new route upgrade button works");
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess()); saved.putBoolean("PlannedSuccess",true);
        f.be.loadWithComponents(saved,h.getLevel().registryAccess()); complete(h,f.be);
        h.assertValueEqual(f.be.getModuleLevel(index),2,"route upgrades physically to levelII");
        int blood=CbcGcPathogenModules.indexOf("blood_transmission");
        f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+blood,module("blood_transmission",1));
        f.be.startCreate(f.player); h.assertTrue(f.be.isCrafting(),"ordinary chassis assembles two valid routes");
        saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putBoolean("PlannedSuccess",false); saved.putLong("PlannedLossMask",1L<<(4+index));
        for(int i=0;i<3;i++) { f.be.loadWithComponents(saved,h.getLevel().registryAccess()); saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess()); }
        h.assertTrue(saved.getLong("PlannedLossMask")==1L<<(4+index),"current high loss bit preserved");
        complete(h,f.be);
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index).isEmpty(),"high bit loses livestock route");
        h.assertFalse(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+blood).isEmpty(),"high bit does not alias blood route at bit20");
        h.succeed();
    }
}
