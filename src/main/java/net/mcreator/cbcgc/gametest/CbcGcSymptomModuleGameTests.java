package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcSymptomModuleGameTests {
    private record Fixture(CbcGcBioWorkbenchBlockEntity be, ServerPlayer player) { }

    private static ItemStack module(String id, int level) {
        return CbcGcModuleItem.create(new CbcGcModuleData(id, level, CbcGcModuleData.CRAFTED_SOURCE, false, 1));
    }

    private static Fixture fixture(GameTestHelper h) {
        var pos = new BlockPos(4, 1, 4);
        h.setBlock(pos, CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be = (CbcGcBioWorkbenchBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "symptom-modules"));
        player.setPos(be.getBlockPos().getX() + .5, be.getBlockPos().getY() + 1, be.getBlockPos().getZ() + .5);
        player.containerMenu = new CbcGcBioWorkbenchMenu(1, player.getInventory(), be);
        be.setItem(0, new ItemStack(CbcGcModItems.GENOME_DSDNA.get()));
        be.setItem(1, new ItemStack(CbcGcModItems.CAPSID_BRICK.get()));
        be.setItem(2, new ItemStack(CbcGcModItems.ENVELOPE_NAKED.get()));
        be.setItem(3, new ItemStack(CbcGcModItems.SURFACE_CLASSIC.get()));
        be.setItem(8, new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        CbcGcBioTubeGameTests.supplyArms(be);
        be.setItem(9, new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get(), 16));
        be.setItem(10, new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get(), 16));
        return new Fixture(be, player);
    }

    private static void complete(GameTestHelper h, CbcGcBioWorkbenchBlockEntity be) {
        be.setSpeed(256);
        for (int i = 0; i < CbcGcBioWorkbenchBlockEntity.CRAFT_TICKS; i++)
            CbcGcBioWorkbenchBlockEntity.serverTick(h.getLevel(), be.getBlockPos(), be.getBlockState(), be);
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void symptomCatalogueKeepsAllLegacyIndicesAndSeverityTiers(GameTestHelper h) {
        var legacy = List.of("air_transmission", "contact_transmission", "object_transmission", "uv_resistance",
                "antiseptic_resistance", "drying_resistance", "immune_masking", "glycan_shield", "rapid_onset",
                "persistence", "cough", "fever", "fatigue", "nausea", "bleeding", "blindness",
                "blood_transmission", "water_transmission");
        for (int i = 0; i < legacy.size(); i++)
            h.assertValueEqual(CbcGcPathogenModules.indexOf(legacy.get(i)), i, "old physical slots and predicates keep their index");
        h.assertValueEqual(CbcGcPathogenModules.MVP.size(), 48, "25 other modules plus 23 symptoms");
        h.assertValueEqual(CbcGcSymptomModules.ALL.size(), 23, "all rewritten symptoms present");
        int[] counts = new int[3];
        for (var symptom : CbcGcSymptomModules.ALL) {
            counts[symptom.severity().nucleotideTier() - 1]++;
            h.assertTrue(CbcGcPathogenModules.MVP.get(CbcGcPathogenModules.indexOf(symptom.id())).category()
                    == CbcGcPathogenModules.Category.SYMPTOMS, "symptom is a real physical module");
            for (int level = 1; level <= 5; level++)
                h.assertTrue(CbcGcModuleItem.data(module(symptom.id(), level)) != null, "all five physical levels valid");
        }
        h.assertTrue(Arrays.equals(counts, new int[]{9, 5, 9}), "nine light, five medium, nine heavy");
        h.assertTrue(CbcGcSymptomModules.find("confusion").severity() == CbcGcSymptomModules.Severity.HEAVY,
                "confusion is heavy, not medium");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void allSymptomCraftingRecipesAndUnlocksAreAbsent(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        for (var symptom : CbcGcSymptomModules.ALL) {
            var id = ResourceLocation.fromNamespaceAndPath("cbc_gc", "bio/module_" + symptom.id());
            h.assertTrue(manager.byKey(id).isEmpty(), "module crafting recipe removed: " + id);
            h.assertTrue(h.getLevel().getServer().getAdvancements().get(
                    ResourceLocation.fromNamespaceAndPath("cbc_gc", "recipes/bio/module_" + symptom.id())) == null,
                    "no dangling module recipe-book unlock");
        }
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void craftedProvenanceCannotInventMobsOrNonSymptomModules(GameTestHelper h) {
        h.assertFalse(new CbcGcModuleData("cough", 1, ResourceLocation.fromNamespaceAndPath("cbc_gc", "invented"), false, 1).valid(),
                "arbitrary non-mob provenance rejected");
        h.assertFalse(new CbcGcModuleData("air_transmission", 1, CbcGcModuleData.CRAFTED_SOURCE, false, 1).valid(),
                "legacy crafting provenance remains limited to symptoms");
        h.assertFalse(new CbcGcModuleData("cough", 1, CbcGcModuleData.CRAFTED_SOURCE, true, 1).valid(),
                "crafted source cannot invent a unique module");
        var encoded = module("critical_exhaustion", 5).save(h.getLevel().registryAccess());
        var restored = ItemStack.parseOptional(h.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) encoded);
        h.assertTrue(CbcGcModuleItem.data(restored).equals(CbcGcModuleItem.data(module("critical_exhaustion", 5))),
                "full crafted component and level survive item save/reload");
        var mobModule = CbcGcModuleItem.create(new CbcGcModuleData("cough", 1, ResourceLocation.withDefaultNamespace("cow"), false, 1));
        h.assertTrue(CbcGcModuleItem.variantKey(mobModule).equals(CbcGcModuleItem.variantKey(module("cough", 1))),
                "recipe identity ignores origin of equivalent modules");
        h.assertFalse(CbcGcModuleItem.variantKey(module("cough", 1)).equals(CbcGcModuleItem.variantKey(module("cough", 2))),
                "recipe identity distinguishes physical levels");
        h.assertFalse(CbcGcModuleItem.variantKey(module("cough", 1)).equals(CbcGcModuleItem.variantKey(module("bleeding", 1))),
                "recipe identity distinguishes symptom IDs for JEI");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void oldModuleCraftingInputsNoLongerProduceAModuleOrConsumeAnything(GameTestHelper h) {
        var f = fixture(h);
        var pos = h.absolutePos(new BlockPos(6, 1, 4));
        h.getLevel().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState());
        var menu = new CraftingMenu(2, f.player.getInventory(), ContainerLevelAccess.create(h.getLevel(), pos));
        f.player.containerMenu = menu;
        menu.getSlot(1).set(new ItemStack(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get()));
        menu.getSlot(2).set(new ItemStack(Items.PAPER));
        menu.getSlot(3).set(new ItemStack(Items.FLINT));
        h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "old thin-skin ingredients have no crafting result");
        menu.clicked(0, 0, ClickType.PICKUP, f.player);
        h.assertTrue(menu.getCarried().isEmpty(), "click cannot manufacture a removed output");
        for (int i = 1; i <= 3; i++) h.assertValueEqual(menu.getSlot(i).getItem().getCount(), 1, "unused ingredients stay intact");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void newHighIndexModuleTransfersAndUpgradePersistWithoutDuplication(GameTestHelper h) {
        var f = fixture(h);
        int index = CbcGcPathogenModules.indexOf("critical_exhaustion");
        f.player.getInventory().setItem(9, module("critical_exhaustion", 1));
        h.assertTrue(f.be.installModule(f.player, index), "last row transfers an actual crafted item");
        h.assertFalse(f.be.installModule(f.player, index), "repeated transfer cannot duplicate item");
        f.be.startUpgrade(f.player, index);
        var saved = f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putBoolean("PlannedSuccess", true);
        f.be.loadWithComponents(saved, h.getLevel().registryAccess());
        complete(h, f.be);
        h.assertValueEqual(f.be.getModuleLevel(index), 2, "last-index upgrade completes at level II");
        h.assertTrue(f.be.extractModule(f.player, index), "new module can be returned");
        h.assertFalse(f.be.extractModule(f.player, index), "replayed extraction has no second item");
        int count = 0;
        for (var stack : f.player.getInventory().items) {
            var data = CbcGcModuleItem.data(stack);
            if (data != null) {
                h.assertTrue(data.moduleId().equals("critical_exhaustion") && data.level() == 2
                        && data.sourceMob().equals(CbcGcModuleData.CRAFTED_SOURCE), "upgrade preserves origin");
                count += stack.getCount();
            }
        }
        h.assertValueEqual(count, 1, "exactly one upgraded physical module");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void highLossBitsSurviveReloadAndDoNotDestroyCollidingLowSlots(GameTestHelper h) {
        var f = fixture(h);
        int high = CbcGcPathogenModules.indexOf("critical_exhaustion");
        int signBit = 31 - CbcGcBioWorkbenchBlockEntity.CHASSIS_SLOTS;
        // int shifts would alias bit38 onto bit6 (object transmission) and sign-extend bit31.
        for (int index : new int[]{2, signBit, high}) {
            String id = CbcGcPathogenModules.MVP.get(index).id();
            var origin = CbcGcSymptomModules.find(id) == null ? ResourceLocation.withDefaultNamespace("cow") : CbcGcModuleData.CRAFTED_SOURCE;
            f.be.setItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST + index,
                    CbcGcModuleItem.create(new CbcGcModuleData(id, 1, origin, false, 1)));
        }
        f.be.startCreate(f.player);
        h.assertTrue(f.be.isCrafting(), "three-module test assembly starts");
        var saved = f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        long losses = (1L << 31) | (1L << (4 + high));
        saved.putBoolean("PlannedSuccess", false);
        saved.putLong("PlannedLossMask", losses);
        for (int i = 0; i < 3; i++) {
            f.be.loadWithComponents(saved, h.getLevel().registryAccess());
            saved = f.be.saveWithoutMetadata(h.getLevel().registryAccess());
            h.assertTrue(saved.getLong("PlannedLossMask") == losses, "reload preserves bits31 and38 exactly");
        }
        complete(h, f.be);
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST + high).isEmpty(), "bit38 loses last module");
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST + signBit).isEmpty(), "bit31 loses its module");
        h.assertFalse(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST + 2).isEmpty(), "bit38 does not alias bit6");
        for (int i = 0; i < 4; i++) h.assertFalse(f.be.getItem(i).isEmpty(), "high bits never lose chassis");
        h.assertFalse(f.be.getItem(8).isEmpty(), "failed batch keeps empty tube");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void olderIntLossMaskStillLoadsAndFinishes(GameTestHelper h) {
        var f = fixture(h);
        f.player.getInventory().setItem(9, module("cough", 1));
        int index = CbcGcPathogenModules.indexOf("cough");
        f.be.installModule(f.player, index);
        f.be.startCreate(f.player);
        var saved = f.be.saveWithoutMetadata(h.getLevel().registryAccess());
        int legacyMask = 1 << (4 + index);
        saved.putBoolean("PlannedSuccess", false);
        saved.putInt("PlannedLossMask", legacyMask);
        f.be.loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(f.be.saveWithoutMetadata(h.getLevel().registryAccess()).getLong("PlannedLossMask") == legacyMask,
                "old active operation promotes int loss mask without reroll");
        complete(h, f.be);
        h.assertTrue(f.be.getItem(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST + index).isEmpty(), "legacy loss still applies");
        h.assertFalse(f.be.getItem(0).isEmpty(), "unselected chassis survives legacy failure");
        h.succeed();
    }
}
