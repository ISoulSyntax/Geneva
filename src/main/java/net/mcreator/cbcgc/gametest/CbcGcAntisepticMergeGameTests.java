package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcAntisepticMergeGameTests {
    private static final String BODY="chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=";
    private record Fixture(CbcGcBioWorkbenchBlockEntity be,ServerPlayer player) { }
    private static ItemStack module(String id,int level) {
        return CbcGcModuleItem.create(new CbcGcModuleData(id,level,ResourceLocation.withDefaultNamespace("cow"),false,1));
    }
    private static Fixture fixture(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);h.setBlock(pos,CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be=(CbcGcBioWorkbenchBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"antiseptic-merge"));
        p.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        be.setItem(0,new ItemStack(CbcGcModItems.GENOME_DSDNA.get()));be.setItem(1,new ItemStack(CbcGcModItems.CAPSID_BRICK.get()));
        be.setItem(2,new ItemStack(CbcGcModItems.ENVELOPE_NAKED.get()));be.setItem(3,new ItemStack(CbcGcModItems.SURFACE_CLASSIC.get()));
        be.setItem(8,new ItemStack(CbcGcModItems.TEST_TUBE.get()));be.setItem(9,new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(),16));
        CbcGcBioTubeGameTests.supplyArms(be);
        be.setItem(10,new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(),16));return new Fixture(be,p);
    }
    private static CompoundTag encoded(GameTestHelper h,int slot,ItemStack item,boolean chemical) {
        var tag=(CompoundTag)item.save(h.getLevel().registryAccess());tag.putByte("Slot",(byte)slot);
        if(chemical)tag.getCompound("components").getCompound("cbc_gc:pathogen_module").putString("module_id","chemical_resistance");
        return tag;
    }
    private static CompoundTag legacy(GameTestHelper h,Fixture f,Map<Integer,ItemStack> modules) {
        var saved=f.be.saveWithoutMetadata(h.getLevel().registryAccess());var entries=new ListTag();
        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.MODULE_FIRST;i++)if(!f.be.getItem(i).isEmpty())entries.add(encoded(h,i,f.be.getItem(i),false));
        modules.forEach((index,item)->entries.add(encoded(h,CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index,item,index==37)));
        saved.put("Items",entries);saved.putInt("PhysicalBioVersion",1);return saved;
    }
    private static void complete(GameTestHelper h,CbcGcBioWorkbenchBlockEntity be) {
        be.setSpeed(256);for(int i=0;i<CbcGcBioWorkbenchBlockEntity.CRAFT_TICKS;i++)CbcGcBioWorkbenchBlockEntity.serverTick(h.getLevel(),be.getBlockPos(),be.getBlockState(),be);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyItemAndNetworkDecodeKeepLevelAndProvenanceButUseOnlyAntisepticId(GameTestHelper h) {
        var item=module("antiseptic_resistance",4);item.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("kept"));
        var decoded=ItemStack.parseOptional(h.getLevel().registryAccess(),encoded(h,0,item,true));
        h.assertTrue(ItemStack.isSameItemSameComponents(decoded,item),"legacy component decoded to canonical ID without changing level, provenance or custom name");
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            buf.writeUtf("chemical_resistance");buf.writeVarInt(5);ResourceLocation.STREAM_CODEC.encode(buf,ResourceLocation.withDefaultNamespace("witch"));buf.writeBoolean(false);buf.writeVarInt(1);
            var data=CbcGcModuleData.STREAM_CODEC.decode(buf);
            h.assertTrue(data.moduleId().equals("antiseptic_resistance") && data.level()==5 && data.sourceMob().getPath().equals("witch"),"old wire record is migrated too");
        } finally {buf.release();}
        h.assertTrue(CbcGcPathogenModules.MVP.stream().noneMatch(m->m.id().equals("chemical_resistance")),"no second module in physical catalogue");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyBlueprintTraceAndInfectionMergeAliasesByMaximumWithoutDoubleBonus(GameTestHelper h) {
        var config=BODY+"antiseptic_resistance:2,chemical_resistance:5,cough:1";var blueprint=CbcGcPathogenBlueprint.parse(config).orElseThrow();
        h.assertValueEqual(blueprint.level("antiseptic_resistance"),5,"maximum level, not summed levels");
        h.assertValueEqual(blueprint.stats().moduleCount(),2,"one resistance plus cough");
        h.assertTrue(Math.abs(CbcGcProgressionModules.calculate(blueprint.levels()).antisepticSurvivalChance()-.10)<.000001,"single ten-percent formula");
        h.assertFalse(blueprint.config().contains("chemical_resistance"),"canonical saved blueprint");
        h.assertTrue(CbcGcPathogenBlueprint.parse(BODY+"antiseptic_resistance:1,antiseptic_resistance:2").isEmpty(),"ordinary duplicate-ID validation is not weakened");
        var id=UUID.randomUUID();var oldTrace=new CbcGcBioTrace(id,config,Long.MAX_VALUE);var canonicalTrace=new CbcGcBioTrace(id,blueprint.config(),Long.MAX_VALUE);
        h.assertTrue(oldTrace.equals(canonicalTrace) && CbcGcTubePathogens.compatible(List.of(oldTrace),List.of(canonicalTrace)),"same strain does not become an incompatible mixture after migration");
        var infection=CbcGcInfection.create(id,blueprint,System.currentTimeMillis());var saved=infection.save();saved.putString("Config",config);
        var restored=CbcGcInfection.load(saved).orElseThrow();h.assertTrue(restored.strainId().equals(id) && restored.blueprint().config().equals(blueprint.config()),"infection keeps identity while migrating configuration");
        var sample=new ItemStack(CbcGcModItems.TEST_TUBE.get());sample.set(CbcGcModDataComponents.STRAIN_ID,id.toString());sample.set(CbcGcModDataComponents.PATHOGEN_CONFIG,config);
        var host=h.spawn(net.minecraft.world.entity.EntityType.COW,2,2,2);long now=System.currentTimeMillis();
        h.assertTrue(CbcGcInfections.assign(host,sample,now)==CbcGcInfections.Assignment.ADDED
                && CbcGcInfections.assign(host,sample,now)==CbcGcInfections.Assignment.ALREADY_PRESENT,"raw legacy specimen does not falsely conflict with its migrated infection");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allLaterMachineSlotsMoveOnceAndDuplicatePhysicalItemIsReturnedOnce(GameTestHelper h) {
        var f=fixture(h);var old=new LinkedHashMap<Integer,ItemStack>();old.put(4,module("antiseptic_resistance",2));old.put(37,module("chemical_resistance",5));
        for(int i=38;i<49;i++)old.put(i,module(CbcGcPathogenModules.MVP.get(i-1).id(),1));
        f.be.loadWithComponents(legacy(h,f,old),h.getLevel().registryAccess());
        h.assertValueEqual(f.be.getModuleLevel(4),5,"stronger item installed");h.assertValueEqual(CbcGcModuleItem.data(f.be.getItem(CbcGcBioWorkbenchBlockEntity.LEGACY_RECOVERY_SLOT)).level(),2,"second physical item preserved separately");
        for(int i=38;i<49;i++)h.assertTrue(ItemStack.isSameItemSameComponents(f.be.getItem(11+i-1),old.get(i)),"later ID/level/provenance retains its proper slot");
        for(int n=0;n<3;n++)f.be.loadWithComponents(f.be.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertValueEqual(f.be.getModuleLevel(4),5,"no second index shift on resave");
        f.be.createMenu(1,f.player.getInventory(),f.player);f.be.createMenu(2,f.player.getInventory(),f.player);
        int recovered=0;for(var item:f.player.getInventory().items)if(CbcGcModuleItem.data(item)!=null)recovered+=item.getCount();
        h.assertValueEqual(recovered,1,"opening GUI twice cannot duplicate the recovered item");h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.LEGACY_RECOVERY_SLOT).isEmpty(),"recovery slot emptied only after item delivery");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void paidLegacyChemicalUpgradeKeepsItsExactTargetEvenWithStrongerAntisepticInstalled(GameTestHelper h) {
        var f=fixture(h);f.be.setItem(15,module("antiseptic_resistance",2));f.be.startUpgrade(f.player,4);
        int kits=f.be.getItem(10).getCount();var saved=legacy(h,f,Map.of(4,module("antiseptic_resistance",5),37,module("chemical_resistance",2)));
        saved.putInt("UpgradeIndex",37);saved.putBoolean("PlannedSuccess",true);f.be.loadWithComponents(saved,h.getLevel().registryAccess());complete(h,f.be);
        h.assertValueEqual(f.be.getModuleLevel(4),3,"paid old level-II chemical item upgraded exactly once, not stronger level-V item");
        h.assertValueEqual(CbcGcModuleItem.data(f.be.getItem(CbcGcBioWorkbenchBlockEntity.LEGACY_RECOVERY_SLOT)).level(),5,"unrelated stronger item retained");
        h.assertValueEqual(f.be.getItem(10).getCount(),kits,"migration does not charge upgrade twice");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void failedLegacySynthesisPreservesIndependentLossRollsIncludingRecoveredAndLastModule(GameTestHelper h) {
        var f=fixture(h);f.be.setItem(15,module("antiseptic_resistance",5));f.be.startCreate(f.player);
        var saved=legacy(h,f,Map.of(4,module("antiseptic_resistance",5),37,module("chemical_resistance",1),38,module("fire_resistance",1),48,module("livestock_transmission",1)));
        saved.putBoolean("PlannedSuccess",false);saved.putLong("PlannedLossMask",(1L<<41)|(1L<<52));
        saved.putString("PlannedConfig",BODY+"antiseptic_resistance:5,chemical_resistance:1,fire_resistance:1,livestock_transmission:1");
        f.be.loadWithComponents(saved,h.getLevel().registryAccess());f.be.loadWithComponents(f.be.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());complete(h,f.be);
        h.assertValueEqual(f.be.getModuleLevel(4),5,"unmarked original antiseptic survives");
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.LEGACY_RECOVERY_SLOT).isEmpty(),"marked duplicate is lost according to its already frozen roll");
        h.assertValueEqual(f.be.getModuleLevel(CbcGcPathogenModules.indexOf("fire_resistance")),1,"next-index fire module is not accidentally consumed");
        h.assertValueEqual(f.be.getModuleLevel(CbcGcPathogenModules.indexOf("livestock_transmission")),0,"old final loss bit52 remapped to active final slot");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void successfulLegacySynthesisConsumesBothOriginalItemsAndOutputsOneCanonicalResistance(GameTestHelper h) {
        var f=fixture(h);f.be.setItem(15,module("antiseptic_resistance",2));f.be.startCreate(f.player);
        var saved=legacy(h,f,Map.of(4,module("antiseptic_resistance",2),37,module("chemical_resistance",4)));
        saved.putBoolean("PlannedSuccess",true);saved.putString("PlannedConfig",BODY+"antiseptic_resistance:2,chemical_resistance:4");
        int amino=f.be.getItem(9).getCount(),nucleotide=f.be.getItem(10).getCount();f.be.loadWithComponents(saved,h.getLevel().registryAccess());complete(h,f.be);
        h.assertTrue(f.be.getItem(15).isEmpty() && f.be.getItem(CbcGcBioWorkbenchBlockEntity.LEGACY_RECOVERY_SLOT).isEmpty(),"successful already-paid synthesis consumes both original physical inputs");
        var config=f.be.getItem(4).get(CbcGcModDataComponents.PATHOGEN_CONFIG);var blueprint=CbcGcPathogenBlueprint.parse(config).orElseThrow();
        h.assertTrue(!config.contains("chemical_resistance") && blueprint.level("antiseptic_resistance")==4 && blueprint.stats().moduleCount()==1,"output contains one merged module at strongest level");
        h.assertTrue(f.be.getItem(9).getCount()==amino && f.be.getItem(10).getCount()==nucleotide,"no new charge on old operation");h.succeed();
    }
}
