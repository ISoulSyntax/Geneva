package net.mcreator.cbcgc.gametest;

import com.mojang.authlib.GameProfile;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcBloodSample;
import net.mcreator.cbcgc.bio.CbcGcImmuneData;
import net.mcreator.cbcgc.block.entity.CbcGcMedicalAnalyzerBlockEntity;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.mcreator.cbcgc.menu.CbcGcMedicalAnalyzerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcMedicalAnalyzerGameTests {
    @GameTest(template="empty",timeoutTicks=80)
    public static void labCounterIsPublicButPatientRecordsStayPrivate(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);
        h.setBlock(pos,CbcGcModBlocks.MEDICAL_ANALYZER.get().defaultBlockState());
        var be=(CbcGcMedicalAnalyzerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"lab-window"));
        p.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        var snapshot=CbcGcImmuneData.get(h.getLevel()).capture(p.getUUID(),List.of());
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),
                p.getUUID(),"PrivateDonor",0xAB1030,1,Optional.of(snapshot)));
        be.setItem(0,tube);
        be.setItem(1,new ItemStack(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get(),CbcGcBioConfig.analysisCost()));
        be.setItem(2,new ItemStack(net.minecraft.world.item.Items.PAPER));
        var registries=h.getLevel().registryAccess();
        var before=be.getUpdateTag(registries);
        h.assertTrue(before.getIntArray("LabIcons")[1]==net.minecraft.world.item.Item.getId(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get()),
                "nearby observers see the chosen kit");
        h.assertTrue(be.activate(p),"prepaid run");
        var busy=be.getUpdateTag(registries);
        h.assertTrue(busy.getBoolean("LabWorking") && busy.getInt("LabTint")==0xAB1030
                && busy.getIntArray("LabIcons")[1]==0,"tube tint and consumed supplies update on start");
        h.assertFalse(busy.contains("Items") || busy.contains("PaidSnapshot") || busy.contains("MedicalPendingReport")
                || busy.toString().contains("PrivateDonor"),"counter does not reveal the sample, report or patient");
        h.runAfterDelay(5,()->{
            h.assertTrue(be.data.get(0)==0 && be.data.get(6)==0,"unpowered preview is stationary");
            h.setBlock(pos.south(),com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,net.minecraft.core.Direction.NORTH));
        });
        h.succeedWhen(()->{
            h.assertTrue(be.data.get(6)>0 && be.data.get(0)>0,"real rear drive advances the menu");
            h.assertTrue(be.hasNetwork() && be.getOrCreateNetwork().getActualStressOf(be)==4*Math.abs(be.getSpeed()),
                    "Create charges the network for the medical drive");
            h.assertTrue(CbcGcSyringeItem.sample(be.getItem(0)).snapshotId().orElseThrow().equals(snapshot),"real sample intact");
        });
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void oldPaidAnalysisCanBeClaimedWithPaper(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.MEDICAL_ANALYZER.get().defaultBlockState());
        var machine=(CbcGcMedicalAnalyzerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"legacy-medical"));
        player.setPos(machine.getBlockPos().getX()+.5,machine.getBlockPos().getY()+1,machine.getBlockPos().getZ()+.5);
        var data=CbcGcImmuneData.get(h.getLevel());var snapshot=data.capture(player.getUUID(),List.of());
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),
                player.getUUID(),"donor",0xAA0000,1,Optional.of(snapshot)));
        machine.setItem(0,tube);
        var saved=machine.saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putUUID("PaidSnapshot",snapshot);saved.putInt("MedicalProgress",1);saved.putInt("MedicalTotal",1);
        machine.loadWithComponents(saved,h.getLevel().registryAccess());
        h.assertTrue(machine.ready(),"old paid result survives update");
        h.assertFalse(machine.activate(player),"cannot claim without paper");
        machine.setItem(2,new ItemStack(net.minecraft.world.item.Items.PAPER));
        h.assertTrue(machine.activate(player),"old paid result can be claimed without paying kit again");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcMedicalReport.matches(machine.getItem(3),tube),"old result prints for original sample");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oldOrForgedSamplesDoNotConsumeKits(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.MEDICAL_ANALYZER.get().defaultBlockState());
        var machine=(CbcGcMedicalAnalyzerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"medical-reject"));
        player.setPos(machine.getBlockPos().getX()+.5,machine.getBlockPos().getY()+1,machine.getBlockPos().getZ()+.5);
        machine.setItem(1,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),CbcGcBioConfig.analysisCost()));
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),
                UUID.randomUUID(),"old",0xAA0000,1));
        machine.setItem(0,tube);
        h.assertFalse(machine.activate(player),"old sample without snapshot rejected");
        var donor=UUID.randomUUID();var snapshot=CbcGcImmuneData.get(h.getLevel()).capture(donor,List.of());
        tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),
                UUID.randomUUID(),"wrong donor",0xAA0000,1,Optional.of(snapshot)));
        h.assertFalse(machine.activate(player),"another donor cannot claim snapshot");
        h.assertValueEqual(machine.getItem(1).getCount(),CbcGcBioConfig.analysisCost(),"invalid samples never charge kits");
        h.assertTrue(CbcGcModBlocks.MEDICAL_ANALYZER.get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),"pickaxe can recover machine");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void paidSnapshotSurvivesReloadAndPrintsOnce(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.MEDICAL_ANALYZER.get().defaultBlockState());
        var machine=(CbcGcMedicalAnalyzerBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"medical-test"));
        player.setPos(machine.getBlockPos().getX()+.5,machine.getBlockPos().getY()+1,machine.getBlockPos().getZ()+.5);
        var menu=new CbcGcMedicalAnalyzerMenu(1,player.getInventory(),machine);player.containerMenu=menu;
        var data=CbcGcImmuneData.get(h.getLevel());
        var strain=UUID.randomUUID();data.registerNewStrain(strain);
        var snapshot=data.capture(player.getUUID(),List.of(strain));
        var blood=new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),player.getUUID(),"donor",0xAA0000,1,Optional.of(snapshot));
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood);
        machine.setItem(0,tube);machine.setItem(1,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),CbcGcBioConfig.analysisCost()+2));
        h.assertFalse(menu.clickMenuButton(player,0),"paper is required before payment");
        h.assertValueEqual(machine.getItem(1).getCount(),CbcGcBioConfig.analysisCost()+2,"missing paper never charges");
        var marked=new ItemStack(net.minecraft.world.item.Items.PAPER);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                marked,tag->tag.putString("owner","other mod"));
        h.assertFalse(menu.getSlot(2).mayPlace(marked) || machine.canPlaceItem(2,marked),"reject marked paper at both entrances");
        machine.setItem(2,marked);
        h.assertFalse(menu.clickMenuButton(player,0),"marked paper is not payment");
        machine.setItem(2,new ItemStack(net.minecraft.world.item.Items.PAPER,2));
        h.assertTrue(menu.clickMenuButton(player,0),"paid operation starts");
        h.assertValueEqual(machine.getItem(1).getCount(),2,"kits charged once");
        h.assertValueEqual(machine.getItem(2).getCount(),1,"one sheet charged");
        h.assertFalse(menu.clickMenuButton(player,0),"cannot restart while working");
        h.assertTrue(machine.removeItem(0,1).isEmpty(),"sample locked while working");
        machine.setSpeed(0);machine.serverTick();h.assertValueEqual(machine.data.get(0),0,"no rotation means no progress");
        machine.setSpeed(256);machine.serverTick();
        var saved=machine.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(saved.contains("MedicalPendingReport") &&
                !machine.getUpdateTag(h.getLevel().registryAccess()).contains("MedicalPendingReport"),"pending report is disk-only");
        machine.loadWithComponents(saved,h.getLevel().registryAccess());
        h.assertTrue(machine.working(),"paid operation restored");
        h.assertValueEqual(machine.data.get(0),1,"progress restored");
        machine.setSpeed(256);
        for(int i=0;i<CbcGcBioConfig.analysisTicks();i++)machine.serverTick();
        h.assertTrue(machine.ready(),"analysis finishes with rotation");
        var report=machine.getItem(3);
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcMedicalReport.matches(report,tube),"printed result matches sample");
        h.assertFalse(menu.clickMenuButton(player,0),"cannot print without another operation");
        h.assertValueEqual(machine.getItem(1).getCount(),2,"operation does not charge twice");
        h.assertTrue(CbcGcSyringeItem.sample(machine.getItem(0)).equals(blood),"original sample remains");
        var recipe=new net.mcreator.cbcgc.item.CbcGcAttachMedicalReportRecipe(net.minecraft.world.item.crafting.CraftingBookCategory.MISC);
        var input=net.minecraft.world.item.crafting.CraftingInput.of(2,1,List.of(report,tube));
        h.assertTrue(recipe.matches(input,h.getLevel()),"report attaches to original sample");
        var labeled=recipe.assemble(input,h.getLevel().registryAccess());
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(labeled).hasUUID("Snapshot"),"output keeps the printed report");
        h.assertTrue(CbcGcSyringeItem.sample(labeled).equals(blood),"attaching preserves blood sample");
        var other=tube.copy();other.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(blood.donorType(),blood.donor(),blood.donorName(),blood.rgb(),blood.collectedAt(),Optional.of(UUID.randomUUID())));
        h.assertFalse(recipe.matches(net.minecraft.world.item.crafting.CraftingInput.of(2,1,List.of(report,other)),h.getLevel()),"different sample rejected");
        net.mcreator.cbcgc.bio.CbcGcTubePathogens.empty(labeled);
        h.assertFalse(net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(labeled).hasUUID("Snapshot"),"emptying removes old label");
        machine.removeItem(0,1);
        h.assertFalse(machine.ready(),"taking sample invalidates machine result");
        h.succeed();
    }
}
