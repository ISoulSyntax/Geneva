package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcBioWorkbenchPartBlock;
import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.mcreator.cbcgc.fluid.CbcGcGasMath;
import net.mcreator.cbcgc.fluid.CbcGcInstantReactions;
import net.mcreator.cbcgc.fluid.CbcGcWind;
import net.mcreator.cbcgc.gasmask.CbcGcBacktankAir;
import net.mcreator.cbcgc.gasmask.CbcGcHazmatSuit;
import net.mcreator.cbcgc.gasmask.CbcGcInstalledFilter;
import net.mcreator.cbcgc.gasmask.CbcGcSevaSuit;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem;
import net.mcreator.cbcgc.procedures.ChlorineGasPoisonEffectProcedure;
import net.mcreator.cbcgc.procedures.SulfuricAcidEffectProcedure;
import net.mcreator.cbcgc.create.CbcGcChlorineQuenchingFanType;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.munitions.GasCloudEntity;

import java.util.List;

/**
 * Игровые автотесты: механики, которые нельзя проверить без мира.
 *
 * <p>Шаблон {@code empty} — наша структура {@code data/cbc_gc/structure/empty.nbt}:
 * пустая комната 9x5x9. В ней ставится пол, спавнится зомби и вызывается та же логика,
 * что и в игре; никаких «тестовых» веток в основном коде нет.
 */
@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcGameTests {

    /** Прогресс не должен уходить вперёд от тика мира без реального вращения. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void bioWorkbenchPausesWithoutShaft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        helper.setBlock(pos, CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be = (net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity) helper.getLevel()
                .getBlockEntity(helper.absolutePos(pos));
        var nbt = be.saveWithoutMetadata(helper.getLevel().registryAccess());
        nbt.putInt("CraftProgress", 40);
        nbt.putInt("CraftTotal", 200);
        nbt.putInt("CraftResult", 0);
        nbt.putInt("PhysicalBioVersion",1);
        nbt.putBoolean("Crafting",true);
        nbt.putString("PlannedConfig","fixture");
        nbt.putString("PlannedStrain",java.util.UUID.randomUUID().toString());
        be.loadWithComponents(nbt, helper.getLevel().registryAccess());
        for (int i=0;i<20;i++)
            net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity.serverTick(helper.getLevel(),
                    be.getBlockPos(),be.getBlockState(),be);
        helper.assertTrue(be.isCrafting() && Math.abs(be.getCraftProgressFraction()-.2F)<.001F,
                "zero speed must preserve the in-progress batch");
        be.setSpeed(128);
        net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity.serverTick(helper.getLevel(),be.getBlockPos(),be.getBlockState(),be);
        helper.assertTrue(Math.abs(be.getCraftProgressFraction()-.2025F)<.001F,"rotation must resume, not restart");
        be.setSpeed(0);
        var saved = be.saveWithoutMetadata(helper.getLevel().registryAccess());
        be.loadWithComponents(saved,helper.getLevel().registryAccess());
        helper.assertTrue(Math.abs(be.getAnimationProgress(.9F)-.2025F)<.001F,
                "paused pose and progress must survive reload without interpolation drift");
        be.setSpeed(-128);
        net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity.serverTick(helper.getLevel(),be.getBlockPos(),be.getBlockState(),be);
        helper.assertTrue(Math.abs(be.getCraftProgressFraction()-.205F)<.001F,"reverse rotation must also power synthesis");
        helper.succeed();
    }

    /** Трёхблочный объём, ограниченная верхняя коллизия, разбор без сиротских частей. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void bioWorkbenchPartsAreRemovedWithController(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(4,1,4));
        var block = (net.mcreator.cbcgc.block.CbcGcBioWorkbenchBlock)CbcGcModBlocks.BIO_WORKBENCH.get();
        BlockState state = block.defaultBlockState();
        helper.getLevel().setBlock(pos,state,3);
        var machine=(net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity)helper.getLevel().getBlockEntity(pos);
        machine.setItem(0,new ItemStack(Items.EMERALD));
        var parts=block.occupied(pos);
        helper.assertValueEqual(parts.size(),2,"reserved block volume");
        for (BlockPos part:parts) {
            BlockState at=helper.getLevel().getBlockState(part);
            helper.assertTrue(at.getBlock() instanceof net.mcreator.cbcgc.block.CbcGcBioWorkbenchPartBlock,
                    "every cell in machine volume must be reserved");
            helper.assertTrue(net.mcreator.cbcgc.block.CbcGcBioWorkbenchPartBlock.controller(part,at).equals(pos),
                    "part must resolve exactly its controller");
        }
        BlockPos top=pos.above(2);
        helper.assertTrue(Math.abs(helper.getLevel().getBlockState(top).getCollisionShape(helper.getLevel(),top)
                .max(net.minecraft.core.Direction.Axis.Y)-.3)<.0001,"height must be exactly 2.3 blocks");
        helper.getLevel().destroyBlock(top,false);
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(),"breaking upper part must dismantle base");
        for(BlockPos part:parts) helper.assertTrue(helper.getLevel().getBlockState(part).isAir(),"no orphan parts");
        var drops=helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(3));
        int emeralds=drops.stream().filter(item->item.getItem().is(Items.EMERALD))
                .mapToInt(item->item.getItem().getCount()).sum();
        helper.assertValueEqual(emeralds,1,"inventory must drop exactly once when any part breaks");
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void legacyWorkbenchRetainsControllerAndReleasesFloor(GameTestHelper helper) {
        var level=helper.getLevel();
        var old=ResourceLocation.parse("cbc_gc:bio_workbench_wide");
        var oldItem=new net.minecraft.nbt.CompoundTag();
        oldItem.putString("id",old.toString());
        oldItem.putInt("count",3);
        var stack=ItemStack.parse(level.registryAccess(),oldItem).orElseThrow();
        helper.assertTrue(stack.is(CbcGcModItems.BIO_WORKBENCH.get()) && stack.getCount()==3,"legacy inventory alias");
        var oldState=new net.minecraft.nbt.CompoundTag();
        oldState.putString("Name",old.toString());
        var props=new net.minecraft.nbt.CompoundTag();
        props.putString("facing","east");
        oldState.put("Properties",props);
        var state=BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,oldState).getOrThrow();
        helper.assertTrue(state.is(CbcGcModBlocks.BIO_WORKBENCH.get())
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ==net.minecraft.core.Direction.EAST,"legacy controller and orientation");
        helper.assertTrue(level.getRecipeManager().byKey(old.withPrefix("bio/")).isEmpty(),"no wide recipe");
        var root=helper.absolutePos(new BlockPos(4,1,4));
        level.setBlock(root,state,3);
        var be=(net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity)level.getBlockEntity(root);
        be.setItem(0,new ItemStack(Items.EMERALD));
        var side=root.north(2).east();
        level.setBlock(side,CbcGcModBlocks.BIO_WORKBENCH_PART.get().defaultBlockState()
                .setValue(CbcGcBioWorkbenchPartBlock.OFFSET,45),3);
        CbcGcBioWorkbenchPartBlock.onChunkLoad(new net.neoforged.neoforge.event.level.ChunkEvent.Load(level.getChunkAt(side),false));
        helper.runAfterDelay(4,()->{
            helper.assertTrue(level.isEmptyBlock(side),"old side strip released");
            helper.assertTrue(level.getBlockEntity(root)==be && be.getItem(0).is(Items.EMERALD),"controller contents preserved");
            helper.assertTrue(level.getBlockState(root.above(2)).is(CbcGcModBlocks.BIO_WORKBENCH_PART.get()),"upper part retained");
            helper.succeed();
        });
    }

    /** Реальная сеть Create, а не только setSpeed: проверяем расход SU на заднем валу. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bioWorkbenchConnectsToRearMotor(GameTestHelper helper) {
        BlockPos p=new BlockPos(2,1,3);
        helper.setBlock(p,CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        helper.setBlock(p.south(),com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,net.minecraft.core.Direction.NORTH));
        helper.runAfterDelay(20,()-> {
            var be=(net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity)helper.getLevel().getBlockEntity(helper.absolutePos(p));
            helper.assertTrue(be.getSpeed()!=0,"rear motor must drive bio workbench");
            helper.assertTrue(be.hasNetwork() && be.getOrCreateNetwork().getActualStressOf(be)==12*Math.abs(be.getSpeed()),"actual workbench SU");
            var block=(net.mcreator.cbcgc.block.CbcGcBioWorkbenchBlock)be.getBlockState().getBlock();
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL)
                helper.assertTrue(block.hasShaftTowards(helper.getLevel(),be.getBlockPos(),be.getBlockState(),dir)
                        ==(dir==net.minecraft.core.Direction.SOUTH),"shaft connects only at rear");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void filterBlocksChlorineVapor(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        ItemStack mask = gasMask();
        helper.assertFalse(mask.isEmpty(), "Create: Big Cannons gas mask is missing");

        ItemStack filter = new ItemStack(CbcGcModItems.FILTER_BLOOD.get());
        mask.set(CbcGcModDataComponents.INSTALLED_FILTER.get(),
                new CbcGcInstalledFilter(filter));
        zombie.setItemSlot(EquipmentSlot.HEAD, mask);

        CbcGcCwaFluids.Agent chlorine = CbcGcCwaFluids.agent("chlorine");
        helper.assertTrue(chlorine != null, "chlorine agent is not registered");

        CbcGcCwaFluids.apply(zombie, chlorine, false, CbcGcCwaFluids.Exposure.VAPOR, 10);
        helper.assertFalse(zombie.hasEffect(CbcGcModMobEffects.CHLORINE_GAS_POISON),
                "a gas mask with a blood filter must block chlorine vapour");

        mask.remove(CbcGcModDataComponents.INSTALLED_FILTER.get());
        CbcGcCwaFluids.apply(zombie, chlorine, false, CbcGcCwaFluids.Exposure.VAPOR, 10);
        helper.assertTrue(zombie.hasEffect(CbcGcModMobEffects.CHLORINE_GAS_POISON),
                "a bare gas mask must not block chlorine vapour");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void filterDurabilityCountsDown(GameTestHelper helper) {
        ItemStack mask = gasMask();
        helper.assertFalse(mask.isEmpty(), "Create: Big Cannons gas mask is missing");

        ItemStack filter = new ItemStack(CbcGcModItems.FILTER_ACID.get());
        CbcGcInstalledFilter installed = new CbcGcInstalledFilter(filter);
        mask.set(CbcGcModDataComponents.INSTALLED_FILTER.get(), installed);

        CbcGcInstalledFilter stored = mask.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        helper.assertTrue(stored != null, "filter component must be readable from the mask");
        helper.assertValueEqual(stored.remainingTicks(), 3600,
                "a fresh filter must have 3600 ticks of lifetime");
        helper.assertValueEqual(stored.withDamage(1800).remainingTicks(), 1800,
                "1800 ticks of wear must leave 1800 ticks");
        helper.assertValueEqual(stored.withDamage(3600).remainingTicks(), 0,
                "a used-up filter must clamp to zero");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void hazmatNeedsFullSetAndAnkleDepth(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        ItemStack mask = gasMask();
        helper.assertFalse(mask.isEmpty(), "Create: Big Cannons gas mask is missing");
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(CbcGcModItems.HAZMAT_SUIT.get()));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(CbcGcModItems.HAZMAT_LEGGINGS.get()));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(CbcGcModItems.HAZMAT_BOOTS.get()));
        zombie.setItemSlot(EquipmentSlot.HEAD, mask);

        BlockPos feet = new BlockPos(3, 2, 3);
        helper.setBlock(feet.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(feet, CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
        helper.setBlock(feet.above(), Blocks.AIR.defaultBlockState());

        BlockPos absoluteFeet = helper.absolutePos(feet);
        CbcGcCwaFluids.Agent acid = CbcGcCwaFluids.agent("sulfuric_acid");
        helper.assertTrue(acid != null, "sulfuric acid agent is not registered");

        helper.assertTrue(CbcGcHazmatSuit.protectsFromContact(helper.getLevel(), zombie,
                        absoluteFeet, absoluteFeet, acid, false),
                "full hazmat set must protect at ankle depth");

        helper.setBlock(feet.above(), CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
        helper.assertFalse(CbcGcHazmatSuit.protectsFromContact(helper.getLevel(), zombie,
                        absoluteFeet, absoluteFeet, acid, false),
                "acid above the first leg block must soak even a full set");

        helper.setBlock(feet.above(), Blocks.AIR.defaultBlockState());
        zombie.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        helper.assertFalse(CbcGcHazmatSuit.protectsFromContact(helper.getLevel(), zombie,
                        absoluteFeet, absoluteFeet, acid, false),
                "a missing pair of boots must disable the full-set bonus");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void acidDamagesAndBreaksArmorEveryTenTicks(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        // У зомби врождённые 2 единицы брони — для проверки самого урона обнуляем их.
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                .setBaseValue(0.0D);
        zombie.addEffect(new MobEffectInstance(CbcGcModMobEffects.SULFURIC_ACID_SOAKED,
                200, 0));
        zombie.setHealth(20.0F);

        zombie.tickCount = 0;
        zombie.invulnerableTime = 0;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);

        helper.assertTrue(Math.abs(zombie.getHealth() - 17.0F) < 0.001F,
                "acid must deal 3.0 damage (1.5 hearts), health was " + zombie.getHealth());

        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setHealth(20.0F);
        zombie.tickCount = 10;
        zombie.invulnerableTime = 0;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);

        helper.assertTrue(zombie.getHealth() < 20.0F, "armoured hit must still hurt");
        helper.assertValueEqual(zombie.getItemBySlot(EquipmentSlot.HEAD).getDamageValue(), 20,
                "acid must remove 20 durability from every armour piece");

        zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        zombie.setHealth(20.0F);
        zombie.tickCount = 1;
        zombie.invulnerableTime = 0;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertTrue(Math.abs(zombie.getHealth() - 20.0F) < 0.001F,
                "damage must not fire on a non-period tick");

        zombie.tickCount = 10;
        zombie.invulnerableTime = 0;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertTrue(Math.abs(zombie.getHealth() - 17.0F) < 0.001F,
                "damage must fire again ten ticks later, health was " + zombie.getHealth());

        helper.succeed();
    }

    /** Обе руки разъедаются с тем же периодом, даже при не прошедшем уроне здоровью. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void acidCorrodesBothHands(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack shield = new ItemStack(Items.SHIELD);
        zombie.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        zombie.setItemSlot(EquipmentSlot.OFFHAND, shield);
        zombie.tickCount = 10;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertValueEqual(pickaxe.getDamageValue(), 0, "no acid means no corrosion");
        zombie.addEffect(new MobEffectInstance(CbcGcModMobEffects.SULFURIC_ACID_SOAKED, 200, 0));
        zombie.tickCount = 11;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertValueEqual(pickaxe.getDamageValue(), 0, "corrosion must wait for period tick");
        helper.assertValueEqual(shield.getDamageValue(), 0, "offhand must also wait");
        zombie.tickCount = 20;
        zombie.invulnerableTime = 20;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertValueEqual(pickaxe.getDamageValue(), 20, "main hand must lose 20 durability");
        helper.assertValueEqual(shield.getDamageValue(), 20, "offhand must lose 20 durability");
        pickaxe.setDamageValue(pickaxe.getMaxDamage() - 1);
        zombie.tickCount = 30;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertTrue(zombie.getMainHandItem().isEmpty(), "corroded tool must break");
        helper.assertValueEqual(shield.getDamageValue(), 40, "next period must corrode again");
        helper.succeed();
    }

    /** Химстойкость предмета сохраняется и в руках; обычные предметы не исчезают. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void acidSparesProtectiveItemsInHands(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        zombie.addEffect(new MobEffectInstance(CbcGcModMobEffects.SULFURIC_ACID_SOAKED, 200, 0));
        ItemStack[] items = {
                new ItemStack(CbcGcModItems.HAZMAT_SUIT.get()),
                new ItemStack(CbcGcModItems.SEVA_HELMET.get()),
                new ItemStack(CbcGcModItems.FILTER_ACID.get()),
                new ItemStack(Items.COBBLESTONE)
        };
        for (ItemStack item : items) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
                zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                zombie.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                zombie.setItemSlot(slot, item);
                zombie.setHealth(20.0F);
                zombie.tickCount = 10;
                SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);
                helper.assertValueEqual(item.getDamageValue(), 0, "protected item must not corrode in " + slot);
                helper.assertValueEqual(item.getCount(), 1, "non-corrodible item must remain intact");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void acidAndBaseNeutralize(GameTestHelper helper) {
        BlockPos acid = new BlockPos(3, 2, 3);
        BlockPos base = acid.east();
        helper.setBlock(acid.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(base.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(acid, CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
        helper.setBlock(base, CbcGcModBlocks.SODIUM_HYDROXIDE.get().defaultBlockState());

        BlockState state = helper.getBlockState(acid);
        CbcGcInstantReactions.onRandomTick(helper.getLevel(), helper.absolutePos(acid), state);

        helper.assertBlockPresent(CbcGcModBlocks.NEUTRALIZED_ACID.get(), acid);
        helper.assertBlockPresent(CbcGcModBlocks.NEUTRALIZED_ACID.get(), base);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void bleachAndAcidReleaseChlorineCloud(GameTestHelper helper) {
        if (!ModList.get().isLoaded("createbigcannons")) {
            // Облако — интеграция с CBC; без него проверять нечего, но тест не должен падать.
            helper.succeed();
            return;
        }

        BlockPos acid = new BlockPos(3, 2, 3);
        BlockPos bleach = acid.east();
        helper.setBlock(acid.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(bleach.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(acid, CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
        helper.setBlock(bleach, CbcGcModBlocks.BLEACH.get().defaultBlockState());

        BlockState state = helper.getBlockState(acid);
        CbcGcInstantReactions.onRandomTick(helper.getLevel(), helper.absolutePos(acid), state);

        helper.assertBlockPresent(CbcGcModBlocks.SALT_WATER.get(), acid);
        List<GasCloudEntity> clouds = helper.getLevel().getEntitiesOfClass(GasCloudEntity.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(0, 0, 0)))
                        .inflate(16.0D));
        helper.assertFalse(clouds.isEmpty(), "acid with bleach must spawn a CBC gas cloud");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasFieldExposesEntity(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                .setBaseValue(0.0D);

        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        CbcGcGasField.emitForTest(helper.getLevel(), pos, "chlorine", 0.9F);
        helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), pos, "chlorine")
                        > 0.5F,
                "gas must be stored in the cell");

        CbcGcGasField.exposeForTest(helper.getLevel(), zombie, 10);
        helper.assertTrue(zombie.hasEffect(CbcGcModMobEffects.CHLORINE_GAS_POISON),
                "a cell with chlorine must expose an unprotected entity");

        helper.succeed();
    }

    /**
     * Газ бьёт мобов, а не только игроков.
     *
     * <p>Эффект мобу уже накладывается газовым полем (см. предыдущий тест), но урон и
     * побочные эффекты жили в процедурах на {@code PlayerTickEvent}, поэтому зомби в
     * хлорном облаке только носил иконку. Процедуры переведены на {@code EntityTickEvent};
     * тест вызывает ту же процедуру, что и событие, и проверяет, что зомби замедляется и
     * теряет здоровье.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasEffectDamagesMob(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                .setBaseValue(0.0D);
        zombie.setHealth(20.0F);
        zombie.addEffect(new MobEffectInstance(CbcGcModMobEffects.CHLORINE_GAS_POISON, 200, 0));

        ChlorineGasPoisonEffectProcedure.execute(helper.getLevel(), zombie);
        helper.assertTrue(zombie.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                "chlorine must slow a mob down, not only a player");

        boolean damaged = false;
        for (int attempt = 0; attempt < 400 && !damaged; attempt++) {
            // Урон процедуры случайный, а hurt отсекает повторные удары по invulnerableTime:
            // без сброса второй бросок не дошёл бы до здоровья вовсе.
            zombie.invulnerableTime = 0;
            ChlorineGasPoisonEffectProcedure.execute(helper.getLevel(), zombie);
            damaged = zombie.getHealth() < 20.0F;
        }
        helper.assertTrue(damaged, "chlorine must deal damage to a mob");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasFieldDiffusesAndWallsBlock(GameTestHelper helper) {
        int size = net.mcreator.cbcgc.config.CbcGcConfig.gasCellSize();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        int originX = Math.floorDiv(pos.getX(), size) * size;
        int originY = Math.floorDiv(pos.getY(), size) * size;
        int originZ = Math.floorDiv(pos.getZ(), size) * size;
        BlockPos east = new BlockPos(originX + size, originY + size / 2, originZ + size / 2);
        BlockPos wall = new BlockPos(originX + size, originY + size / 2, originZ + size / 2);

        BlockPos source = new BlockPos(originX + size / 2, originY + size / 2, originZ + size / 2);
        CbcGcGasField.emitForTest(helper.getLevel(), source, "chlorine", 0.9F);
        helper.getLevel().setBlock(wall, Blocks.STONE.defaultBlockState(), 3);

        CbcGcGasField.diffuseForTest(helper.getLevel(), source);
        helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), east, "chlorine")
                        == 0.0F,
                "a solid block on the cell face must stop diffusion");

        helper.getLevel().setBlock(wall, Blocks.AIR.defaultBlockState(), 3);
        CbcGcGasField.emitForTest(helper.getLevel(), source, "chlorine", 0.9F);
        CbcGcGasField.diffuseForTest(helper.getLevel(), source);
        helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), east, "chlorine")
                        > 0.0F,
                "gas must spread into a passable neighbour cell");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasFieldEmitsFromFluidSource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(pos, CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());

        BlockPos absolute = helper.absolutePos(pos);
        CbcGcGasField.discoverAndEmitForTest(helper.getLevel(), absolute);

        helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), absolute,
                        "sulfuric_acid") > 0.0F,
                "a registered acid source must emit into its cell");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasDebugCellsDescribeTheSameHitbox(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        CbcGcGasField.emitForTest(helper.getLevel(), pos, "chlorine", 0.8F);

        var cells = CbcGcGasField.debugCells(helper.getLevel(),
                net.minecraft.world.phys.Vec3.atCenterOf(pos), 16.0D, 64);
        helper.assertFalse(cells.isEmpty(), "debug snapshot must contain the emitted cell");
        var cell = cells.get(0);
        helper.assertTrue(cell.size() == net.mcreator.cbcgc.config.CbcGcConfig.gasCellSize(),
                "debug cell size must match the configured cell size");
        helper.assertTrue(cell.concentration() >= 0.5F, "debug cell must carry concentration");
        helper.assertTrue("chlorine".equals(cell.agent()), "debug cell must name the agent");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void stoneBoxKeepsGasInside(GameTestHelper helper) {
        if (net.mcreator.cbcgc.config.CbcGcConfig.gasCellSize() != 1) {
            // Старый конфиг с крупными ячейками: стена может оказаться внутри ячейки,
            // это документированное ограничение cellSize > 1.
            helper.succeed();
            return;
        }

        BlockPos center = new BlockPos(4, 2, 4);
        helper.setBlock(center, Blocks.AIR.defaultBlockState());
        // Полная каменная оболочка 3x3x3 вокруг одной ячейки воздуха.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    helper.setBlock(center.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }

        BlockPos absolute = helper.absolutePos(center);
        CbcGcGasField.emitForTest(helper.getLevel(), absolute, "chlorine", 0.9F);
        for (int i = 0; i < 8; i++) {
            CbcGcGasField.diffuseForTest(helper.getLevel(), absolute);
        }

        helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), absolute,
                        "chlorine") > 0.0F,
                "gas must stay in the sealed cell");
        for (var direction : net.minecraft.core.Direction.values()) {
            BlockPos outside = absolute.relative(direction, 2);
            helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), outside,
                            "chlorine") == 0.0F,
                    "gas must not cross a solid stone wall: " + direction);
        }

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void windPushesGasDownwind(GameTestHelper helper) {
        // Ветер работает только выше уровня моря: тестовая структура стоит на y=-60,
        // поэтому облако поднимается на открытый воздух, где ветер действительно есть.
        BlockPos absolute = helper.absolutePos(new BlockPos(4, 2, 4))
                .atY(CbcGcGasMath.WIND_MIN_HEIGHT + 8);
        helper.assertTrue(absolute.getY() >= CbcGcGasMath.WIND_MIN_HEIGHT,
                "the wind test must run above sea level");
        CbcGcGasField.emitForTest(helper.getLevel(), absolute, "chlorine", 0.8F);
        CbcGcWind.set(helper.getLevel(), 1.0D, 0.0D, 0.0D, 3.0D);

        for (int i = 0; i < 4; i++) {
            CbcGcGasField.diffuseForTest(helper.getLevel(), absolute);
        }

        float east = CbcGcGasField.concentrationForTest(helper.getLevel(),
                absolute.east(1), "chlorine");
        float west = CbcGcGasField.concentrationForTest(helper.getLevel(),
                absolute.west(1), "chlorine");
        helper.assertTrue(east > west,
                "wind must carry gas downwind: east=" + east + ", west=" + west);

        CbcGcWind.clear(helper.getLevel());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void windCommandSetsAndClearsWind(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var source = server.createCommandSourceStack().withSuppressedOutput();

        server.getCommands().performPrefixedCommand(source,
                "cbc_gc wind set east 2");
        CbcGcWind.Wind wind = CbcGcWind.get(helper.getLevel());
        helper.assertTrue(Math.abs(wind.strength() - 2.0D) < 0.001D,
                "wind strength must be set to 2");
        helper.assertTrue(wind.direction().x > 0.99D, "wind direction must point east");

        server.getCommands().performPrefixedCommand(source, "cbc_gc wind clear");
        helper.assertTrue(CbcGcWind.get(helper.getLevel()).isCalm(),
                "wind clear must reset the wind");

        helper.succeed();
    }

    /**
     * Нагрузочный зонд: заполняет поле и измеряет стоимость прохода диффузии.
     *
     * <p>Это не строгий тест производительности (железо у всех разное), а замер для лога:
     * видно, сколько миллисекунд стоит бюджет {@code maxActiveCellsPerLevel} при ветре.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void gasFieldPerformanceProbe(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(0, 2, 0));
        int cells = 0;
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                if (dx * dx + dz * dz > 18 * 18) {
                    continue;
                }
                for (int dy = 0; dy < 9; dy++) {
                    CbcGcGasField.emitForTest(helper.getLevel(),
                            center.offset(dx, dy, dz), "chlorine", 0.5F);
                    cells++;
                }
            }
        }

        CbcGcWind.set(helper.getLevel(), 1.0D, 0.0D, 0.0D, 2.0D);
        int runs = 10;
        // Прогрев: первые проходы включают JIT и аллокации карт, их нельзя считать.
        for (int i = 0; i < 5; i++) {
            CbcGcGasField.diffuseForTest(helper.getLevel(), center);
        }
        long[] samples = new long[runs];
        long total = 0L;
        long max = 0L;
        for (int i = 0; i < runs; i++) {
            long start = System.nanoTime();
            CbcGcGasField.diffuseForTest(helper.getLevel(), center);
            long elapsed = System.nanoTime() - start;
            samples[i] = elapsed;
            total += elapsed;
            max = Math.max(max, elapsed);
        }
        java.util.Arrays.sort(samples);
        double averageMs = total / (double) runs / 1_000_000.0D;
        double medianMs = samples[runs / 2] / 1_000_000.0D;
        double maxMs = max / 1_000_000.0D;
        CbcGcMod.LOGGER.info(
                "GAS PERF: cells={} budget={} updateInterval={} median={} ms avg={} ms max={} ms",
                cells, net.mcreator.cbcgc.config.CbcGcConfig.gasMaxActiveCellsPerLevel(),
                net.mcreator.cbcgc.config.CbcGcConfig.gasUpdateIntervalTicks(),
                String.format(java.util.Locale.ROOT, "%.2f", medianMs),
                String.format(java.util.Locale.ROOT, "%.2f", averageMs),
                String.format(java.util.Locale.ROOT, "%.2f", maxMs));

        // Небольшое облако — типичный случай, а не худший.
        CbcGcGasField.clearForTest(helper.getLevel());
        int smallCells = 0;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                for (int dy = 0; dy < 3; dy++) {
                    CbcGcGasField.emitForTest(helper.getLevel(),
                            center.offset(dx, dy, dz), "chlorine", 0.5F);
                    smallCells++;
                }
            }
        }
        CbcGcWind.set(helper.getLevel(), 1.0D, 0.0D, 0.0D, 2.0D);
        for (int i = 0; i < 5; i++) {
            CbcGcGasField.diffuseForTest(helper.getLevel(), center);
        }
        samples = new long[runs];
        total = 0L;
        max = 0L;
        for (int i = 0; i < runs; i++) {
            long start = System.nanoTime();
            CbcGcGasField.diffuseForTest(helper.getLevel(), center);
            long elapsed = System.nanoTime() - start;
            samples[i] = elapsed;
            total += elapsed;
            max = Math.max(max, elapsed);
        }
        java.util.Arrays.sort(samples);
        CbcGcMod.LOGGER.info(
                "GAS PERF small: cells={} median={} ms avg={} ms max={} ms",
                smallCells,
                String.format(java.util.Locale.ROOT, "%.2f",
                        samples[runs / 2] / 1_000_000.0D),
                String.format(java.util.Locale.ROOT, "%.2f",
                        total / (double) runs / 1_000_000.0D),
                String.format(java.util.Locale.ROOT, "%.2f",
                        max / 1_000_000.0D));

        CbcGcGasField.clearForTest(helper.getLevel());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasAnalyzerSummarizesNearbyGas(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(3, 2, 3));
        CbcGcGasField.emitForTest(helper.getLevel(), center, "chlorine", 0.7F);
        CbcGcGasField.emitForTest(helper.getLevel(), center.east(2), "chlorine", 0.5F);
        CbcGcGasField.emitForTest(helper.getLevel(), center.west(2), "phosgene", 0.4F);

        var summaries = CbcGcGasField.summarize(helper.getLevel(),
                net.minecraft.world.phys.Vec3.atCenterOf(center), 32.0D, 0.02F, 12);
        helper.assertFalse(summaries.isEmpty(), "analyzer must find gas");

        var chlorine = summaries.stream()
                .filter(summary -> "chlorine".equals(summary.agentKey()))
                .findFirst().orElse(null);
        var phosgene = summaries.stream()
                .filter(summary -> "phosgene".equals(summary.agentKey()))
                .findFirst().orElse(null);
        helper.assertTrue(chlorine != null && chlorine.cells() >= 2,
                "analyzer must count both chlorine cells");
        helper.assertTrue(phosgene != null && phosgene.cells() >= 1,
                "analyzer must report phosgene separately");

        CbcGcGasField.clearForTest(helper.getLevel());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sealedGasDisappearsWithoutSource(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        helper.setBlock(center, Blocks.AIR.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        helper.setBlock(center.offset(dx, dy, dz),
                                Blocks.STONE.defaultBlockState());
                    }
                }
            }
        }
        BlockPos absolute = helper.absolutePos(center);
        CbcGcGasField.emitForTest(helper.getLevel(), absolute, "chlorine", 0.9F);

        // Без источника замурованный газ должен исчезнуть после льготного времени.
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(CbcGcGasField.concentrationForTest(helper.getLevel(), absolute,
                            "chlorine") == 0.0F,
                    "sealed gas without a source must disappear");
            CbcGcGasField.clearForTest(helper.getLevel());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasAnalyzerRadiusCycles(GameTestHelper helper) {
        helper.assertValueEqual(
                net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem.nextRadius(4), 8,
                "4 -> 8");
        helper.assertValueEqual(
                net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem.nextRadius(8), 16,
                "8 -> 16");
        helper.assertValueEqual(
                net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem.nextRadius(16), 32,
                "16 -> 32");
        helper.assertValueEqual(
                net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem.nextRadius(32), 4,
                "32 -> 4");

        ItemStack stack = new ItemStack(CbcGcModItems.GAS_ANALYZER.get());
        stack.set(CbcGcModDataComponents.ANALYZER_RADIUS.get(), 8);
        helper.assertValueEqual(
                net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem.radiusOf(stack), 8,
                "radius must be stored on the item stack");

        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void randomWindCommandToggles(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var source = server.createCommandSourceStack().withSuppressedOutput();

        server.getCommands().performPrefixedCommand(source, "cbc_gc wind random on");
        helper.assertTrue(net.mcreator.cbcgc.fluid.CbcGcRandomWind.isEnabled(
                helper.getLevel()), "random wind must be enabled");

        server.getCommands().performPrefixedCommand(source, "cbc_gc wind random off");
        helper.assertFalse(net.mcreator.cbcgc.fluid.CbcGcRandomWind.isEnabled(
                helper.getLevel()), "random wind must be disabled");

        CbcGcWind.clear(helper.getLevel());
        helper.succeed();
    }

    /**
     * Замкнутый контур S.E.V.A.: пар вещества не проходит, пока сет полный и баллон
     * заряжен.
     *
     * <p>Зомби не имеет curios-слотов, поэтому баллон передаётся явно — той же
     * перегрузкой, которой играл бы curios-путь. Заодно проверяется аккумулятор
     * дробного расхода: 10 тиков × 75 милли — меньше единицы, остаток копится.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void sevaVaporNeedsFullSetAndChargedTank(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        wearFullSeva(zombie);

        CbcGcCwaFluids.Agent chlorine = CbcGcCwaFluids.agent("chlorine");
        helper.assertTrue(chlorine != null, "chlorine agent is not registered");

        ItemStack tank = sevaTank(900);
        helper.assertTrue(CbcGcSevaSuit.protectsVapor(zombie, tank, 10),
                "a full set with a charged tank must block vapour");
        helper.assertValueEqual(BacktankUtil.getAir(tank), 900,
                "the first scan spends less than one whole unit of air");
        helper.assertValueEqual(CbcGcBacktankAir.pendingMilli(zombie.getUUID()), 750,
                "the accumulator must keep the fractional remainder");

        CbcGcSevaSuit.protectsVapor(zombie, tank, 10);
        helper.assertValueEqual(BacktankUtil.getAir(tank), 899,
                "the second scan must release one whole unit (750+750=1500 milli)");
        helper.assertValueEqual(CbcGcBacktankAir.pendingMilli(zombie.getUUID()), 500,
                "the remainder after a whole unit must be 500 milli");

        zombie.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        helper.assertFalse(CbcGcSevaSuit.protectsVapor(zombie, tank, 10),
                "a missing pair of boots must break the sealed circuit");

        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(CbcGcModItems.SEVA_BOOTS.get()));
        helper.assertFalse(CbcGcSevaSuit.protectsVapor(zombie, sevaTank(0), 10),
                "an empty tank must not protect from vapour");
        helper.assertFalse(CbcGcSevaSuit.protectsFromContact(zombie, sevaTank(900), true),
                "a burning agent must never be covered by the suit");

        // Сквозь общий вход: у зомби нет curios-слота спины, поэтому без маски пар
        // доходит — контур собирается только через слот.
        CbcGcCwaFluids.apply(zombie, chlorine, false, CbcGcCwaFluids.Exposure.VAPOR, 10);
        helper.assertTrue(zombie.hasEffect(CbcGcModMobEffects.CHLORINE_GAS_POISON),
                "without a back slot for the tank the suit must not seal");

        CbcGcBacktankAir.forget(zombie.getUUID());
        helper.succeed();
    }

    /**
     * Контакт: контур герметичен на любой глубине — в отличие от ОЗК, окунуться можно
     * и с головой. Горящее вещество и пустой баллон защиту снимают.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void sevaContactSurvivesAnyDepth(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        wearFullSeva(zombie);
        ItemStack tank = sevaTank(900);

        BlockPos feet = new BlockPos(3, 2, 3);
        helper.setBlock(feet.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(feet, CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
        helper.setBlock(feet.above(), CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
        helper.setBlock(feet.above(2), CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());

        helper.assertTrue(CbcGcSevaSuit.protectsFromContact(zombie, tank, false),
                "a sealed suit must protect even fully submerged in acid");
        helper.assertFalse(CbcGcSevaSuit.protectsFromContact(zombie, tank, true),
                "a burning agent must soak through");
        helper.assertFalse(CbcGcSevaSuit.protectsFromContact(zombie, sevaTank(0), false),
                "an empty tank must not seal the suit");

        helper.succeed();
    }

    /**
     * Расход воздуха в облаке: медный водолазный сет — 5 единиц в секунду,
     * S.E.V.A. — 1.5. Считается через аккумулятор милли-единиц, поэтому дробные
     * остатки не теряются и не округляются в большую сторону.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void backtankAirDrainsAtDocumentedRates(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));

        // Медь: 4 скана по 10 тиков = 40 тиков = 2 секунды = ровно 10 воздуха.
        ItemStack copper = sevaTank(900);
        for (int i = 0; i < 4; i++) {
            CbcGcBacktankAir.consume(zombie, copper, 10, CbcGcBacktankAir.DIVING_MILLI_PER_TICK);
        }
        helper.assertValueEqual(BacktankUtil.getAir(copper), 890,
                "the copper diving suit must spend 5 air per second (10 per 2 s)");
        CbcGcBacktankAir.forget(zombie.getUUID());

        // S.E.V.A.: те же 40 тиков = ровно 3 воздуха.
        ItemStack seva = sevaTank(900);
        for (int i = 0; i < 4; i++) {
            CbcGcBacktankAir.consume(zombie, seva, 10, CbcGcBacktankAir.SEVA_MILLI_PER_TICK);
        }
        helper.assertValueEqual(BacktankUtil.getAir(seva), 897,
                "the S.E.V.A. suit must spend 1.5 air per second (3 per 2 s)");
        CbcGcBacktankAir.forget(zombie.getUUID());

        helper.succeed();
    }

    /** Серная кислота разъедает обычную броню, но не костюм S.E.V.A. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void sulfuricAcidSparesSevaArmor(GameTestHelper helper) {
        Zombie zombie = spawnZombie(helper, new BlockPos(3, 2, 3));
        zombie.addEffect(new MobEffectInstance(CbcGcModMobEffects.SULFURIC_ACID_SOAKED,
                200, 0));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(CbcGcModItems.SEVA_HELMET.get()));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.setHealth(20.0F);

        zombie.tickCount = 10;
        zombie.invulnerableTime = 0;
        SulfuricAcidEffectProcedure.execute(helper.getLevel(), zombie);

        helper.assertValueEqual(zombie.getItemBySlot(EquipmentSlot.HEAD).getDamageValue(), 0,
                "the S.E.V.A. helmet must not be corroded by sulfuric acid");
        helper.assertTrue(zombie.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() >= 20,
                "an iron chestplate must still take corrosion damage");

        helper.succeed();
    }

    /** Шлем S.E.V.A. хранит радиус анализатора тем же компонентом, что и прибор. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void sevaHelmetAnalyzerCyclesRadius(GameTestHelper helper) {
        ItemStack helmet = new ItemStack(CbcGcModItems.SEVA_HELMET.get());
        helper.assertValueEqual(CbcGcGasAnalyzerItem.radiusOf(helmet), 32,
                "a fresh helmet must default to the analyzer's base radius");

        helmet.set(CbcGcModDataComponents.ANALYZER_RADIUS.get(), 16);
        helper.assertValueEqual(CbcGcGasAnalyzerItem.radiusOf(helmet), 16,
                "the helmet must keep the analyzer radius on its stack");

        helmet.set(CbcGcModDataComponents.ANALYZER_RADIUS.get(),
                CbcGcGasAnalyzerItem.nextRadius(CbcGcGasAnalyzerItem.radiusOf(helmet)));
        helper.assertValueEqual(CbcGcGasAnalyzerItem.radiusOf(helmet), 32,
                "shift-right-click must cycle the helmet radius 16 -> 32");

        helper.succeed();
    }

    /**
     * Обдув хлором: тип обдува оживает только над блоком хлора и превращает
     * заготовку в закалённую основу по рецепту {@code cbc_gc:chlorine_quenching}.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chlorineQuenchingNeedsChlorineAndTransformsPreform(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        BlockPos absolute = helper.absolutePos(pos);
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());

        CbcGcChlorineQuenchingFanType type = CbcGcChlorineQuenchingFanType.INSTANCE;
        helper.assertTrue(
                com.simibubi.create.api.registry.CreateBuiltInRegistries.FAN_PROCESSING_TYPE
                        .get(CbcGcChlorineQuenchingFanType.ID) == type,
                "the chlorine quenching type must be registered in Create's fan registry");
        helper.assertFalse(type.isValidAt(helper.getLevel(), absolute),
                "air must not count as a quenching medium");

        helper.setBlock(pos, CbcGcModBlocks.CHLORINE.get().defaultBlockState());
        helper.assertTrue(type.isValidAt(helper.getLevel(), absolute),
                "a chlorine block must enable quenching");

        ItemStack preform = new ItemStack(CbcGcModItems.SEVA_PREFORM.get());
        helper.assertTrue(type.canProcess(preform, helper.getLevel()),
                "the preform must have a chlorine-quenching recipe");

        java.util.List<ItemStack> result = type.process(preform, helper.getLevel());
        helper.assertTrue(result != null && !result.isEmpty(),
                "quenching must produce a result");
        helper.assertTrue(result.getFirst().is(CbcGcModItems.SEVA_QUENCHED_BASE.get()),
                "quenching must yield the quenched base");

        helper.succeed();
    }

    /**
     * Админская диагностика газа: топ ячеек и чанков, сводка, поиск ячейки, очистка.
     * Проверяется тот же публичный API, которым пользуются команды {@code /cbc_gc gas}.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasAdminDiagnosticsSeeAndClearField(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        CbcGcGasField.emitForTest(level, pos, "chlorine", 0.6F);

        List<CbcGcGasField.CellInfo> cells = CbcGcGasField.topCells(level, 5);
        helper.assertFalse(cells.isEmpty(), "topCells must see the emitted gas");
        helper.assertTrue(cells.get(0).total() >= 0.5F, "top cell must carry its concentration");
        helper.assertTrue(cells.get(0).agents().containsKey("chlorine"),
                "top cell must list the agent");

        CbcGcGasField.FieldStats stats = CbcGcGasField.stats(level);
        helper.assertTrue(stats.cellSize() > 0, "stats must report the cell size");
        helper.assertTrue(stats.cells() >= 1, "stats must count the cell");
        helper.assertTrue(stats.blocks() >= stats.cells(), "volume must cover every cell");
        helper.assertTrue(stats.perAgent().getOrDefault("chlorine", 0F) > 0F,
                "stats must total chlorine");
        helper.assertTrue(stats.maxConcentration() >= 0.5F,
                "stats must report the peak concentration");
        helper.assertTrue(stats.staleCells() == 0, "gas must live in loaded chunks only");

        helper.assertFalse(CbcGcGasField.topChunks(level, 5).isEmpty(),
                "topChunks must see the emitted gas");
        helper.assertTrue(CbcGcGasField.topChunks(level, 5).get(0).hottest() != null,
                "topChunks must point at the hottest cell for click-to-teleport");
        helper.assertTrue(CbcGcGasField.cellAt(level, pos) != null,
                "cellAt must find the emitted cell");

        int removed = CbcGcGasField.clearGas(level);
        helper.assertTrue(removed >= 1, "clearGas must report removed cells");
        helper.assertTrue(CbcGcGasField.topCells(level, 5).isEmpty(),
                "the field must be empty after clearGas");
        helper.succeed();
    }

    /**
     * Команды {@code /cbc_gc gas} зарегистрированы и выполняются.
     *
     * <p>Дерево команд собирается вторым вызовом {@code dispatcher.register}: проверяем,
     * что brigadier слил литералы и старые подкоманды не пропали.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasAdminCommandsAreRegistered(GameTestHelper helper) throws Exception {
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        ServerLevel level = helper.getLevel();
        CbcGcGasField.emitForTest(level, pos, "chlorine", 0.5F);

        var root = level.getServer().getCommands().getDispatcher().getRoot();
        var cbc = root.getChild("cbc_gc");
        helper.assertTrue(cbc != null, "cbc_gc root must exist");
        helper.assertTrue(cbc.getChild("purge_napalm") != null,
                "merging must keep the old subcommands");
        var gas = cbc.getChild("gas");
        helper.assertTrue(gas != null, "gas subcommand must be registered");
        helper.assertTrue(gas.getChild("stats") != null, "gas stats must be registered");
        helper.assertTrue(gas.getChild("top") != null, "gas top must be registered");
        helper.assertTrue(gas.getChild("chunks") != null, "gas chunks must be registered");
        helper.assertTrue(gas.getChild("here") != null, "gas here must be registered");
        helper.assertTrue(gas.getChild("sources") != null, "gas sources must be registered");
        helper.assertTrue(gas.getChild("tp") != null, "gas tp must be registered");
        helper.assertTrue(gas.getChild("clear") != null, "gas clear must be registered");
        helper.assertTrue(gas.getChild("config") != null, "gas config must be registered");
        helper.assertTrue(gas.getChild("config").getChild("help") != null,
                "gas config help must be registered");
        helper.assertTrue(gas.getChild("watch") != null, "gas watch must be registered");

        var source = level.getServer().createCommandSourceStack()
                .withLevel(level)
                .withPosition(net.minecraft.world.phys.Vec3.atCenterOf(pos));
        var commands = level.getServer().getCommands();
        commands.performPrefixedCommand(source, "cbc_gc gas stats");
        commands.performPrefixedCommand(source, "cbc_gc gas top 3");
        commands.performPrefixedCommand(source, "cbc_gc gas chunks 3");
        commands.performPrefixedCommand(source, "cbc_gc gas sources 1");
        commands.performPrefixedCommand(source, "cbc_gc gas here");
        commands.performPrefixedCommand(source, "cbc_gc gas config");
        commands.performPrefixedCommand(source, "cbc_gc gas config help");
        helper.succeed();
    }

    /**
     * Газовые настройки можно менять на лету: значение обрезается по диапазону, пишется
     * в файл и сразу читается теми же геттерами, которыми пользуется поле.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasConfigCanBeChangedAtRuntime(GameTestHelper helper) {
        helper.assertFalse(CbcGcConfig.gasEntries().isEmpty(), "gas config must expose entries");
        for (CbcGcConfig.GasEntry entry : CbcGcConfig.gasEntries()) {
            helper.assertFalse(entry.description() == null || entry.description().isBlank(),
                    "every gas key must have a description: " + entry.key());
        }
        helper.assertTrue(CbcGcConfig.gasValue("updateIntervalTicks") != null,
                "updateIntervalTicks must be listed");
        helper.assertTrue(CbcGcConfig.setGas("does_not_exist", "1") != null,
                "unknown key must be rejected");
        helper.assertTrue(CbcGcConfig.setGas("updateIntervalTicks", "not-a-number") != null,
                "non-numeric value must be rejected");
        helper.assertTrue(CbcGcConfig.setGas("enabled", "maybe") != null,
                "non-boolean value must be rejected");

        int before = CbcGcConfig.gasUpdateIntervalTicks();
        try {
            helper.assertTrue(CbcGcConfig.setGas("updateIntervalTicks", String.valueOf(before)) == null,
                    "the current value must be accepted");
            helper.assertTrue(CbcGcConfig.gasUpdateIntervalTicks() == before,
                    "setting the same value must not change it");

            helper.assertTrue(CbcGcConfig.setGas("updateIntervalTicks", "1000") == null,
                    "an out-of-range value must be clamped, not rejected");
            helper.assertTrue(CbcGcConfig.gasUpdateIntervalTicks() == 100,
                    "updateIntervalTicks must clamp to the spec maximum");

            int maxCellsBefore = CbcGcConfig.gasMaxActiveCellsPerLevel();
            helper.assertTrue(CbcGcConfig.setGas("maxActiveCellsPerLevel", "0") == null,
                    "a below-range value must be clamped");
            helper.assertTrue(CbcGcConfig.gasMaxActiveCellsPerLevel() > 0,
                    "maxActiveCellsPerLevel must clamp to its lower bound");
            CbcGcConfig.setGas("maxActiveCellsPerLevel", String.valueOf(maxCellsBefore));
        } finally {
            CbcGcConfig.setGas("updateIntervalTicks", String.valueOf(before));
        }
        helper.assertTrue(CbcGcConfig.gasUpdateIntervalTicks() == before,
                "the original interval must be restored");
        helper.succeed();
    }

    /**
     * Облако вещества из жидкостного снаряда: заполняет газовое поле вокруг удара,
     * но не ставит газ в твёрдые блоки.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void shellCloudFillsGasFieldAndSkipsSolids(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CbcGcGasField.clearForTest(level);

        BlockPos floor = new BlockPos(4, 2, 4);
        BlockPos center = new BlockPos(4, 3, 4);
        helper.setBlock(floor, Blocks.STONE.defaultBlockState());

        int placed = CbcGcGasField.emitCloud(level, helper.absolutePos(center), "chlorine", 0.8F, 3);
        helper.assertTrue(placed > 10, "the cloud must fill the cells around the impact");
        helper.assertTrue(CbcGcGasField.concentrationForTest(level, helper.absolutePos(center),
                "chlorine") > 0.5F, "the centre of the cloud must be the densest");
        helper.assertTrue(CbcGcGasField.concentrationForTest(level, helper.absolutePos(floor),
                "chlorine") == 0.0F, "gas must never be placed inside a solid block");

        CbcGcGasField.clearForTest(level);
        helper.succeed();
    }

    /**
     * Ниже уровня моря ветер не двигает газ: под землёй диффузия и плавучесть есть,
     * а сноса по ветру нет.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void windDoesNotMoveGasBelowSeaLevel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CbcGcGasField.clearForTest(level);
        CbcGcWind.clear(level);

        BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
        helper.assertTrue(center.getY() < CbcGcGasMath.WIND_MIN_HEIGHT,
                "the test structure must sit below sea level, got y=" + center.getY());

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(new BlockPos(4 + dx, 1, 4 + dz), Blocks.STONE.defaultBlockState());
                helper.setBlock(new BlockPos(4 + dx, 2, 4 + dz), Blocks.AIR.defaultBlockState());
                helper.setBlock(new BlockPos(4 + dx, 3, 4 + dz), Blocks.AIR.defaultBlockState());
            }
        }

        // Один и тот же опыт дважды: с сильным ветром и в полный штиль. Газ ниже уровня
        // моря обязан разлететься одинаково — ветер не должен менять ни одну сторону.
        float[] windy = diffuseOnce(level, center, 5.0D);
        float[] calm = diffuseOnce(level, center, 0.0D);

        helper.assertTrue(windy[0] > 0.0F && windy[1] > 0.0F, "gas must spread to both sides");
        helper.assertTrue(Math.abs(windy[0] - calm[0]) < 1.0E-4F
                        && Math.abs(windy[1] - calm[1]) < 1.0E-4F,
                "wind must not change below-sea-level diffusion: windy=" + windy[0] + "/" + windy[1]
                        + " calm=" + calm[0] + "/" + calm[1]);

        CbcGcWind.clear(level);
        CbcGcGasField.clearForTest(level);
        helper.succeed();
    }

    /** @return концентрация хлора к востоку и к западу от центра после одного прохода */
    private static float[] diffuseOnce(ServerLevel level, BlockPos center, double windStrength) {
        CbcGcGasField.clearForTest(level);
        CbcGcWind.clear(level);
        if (windStrength > 0.0D) {
            CbcGcWind.set(level, 1.0D, 0.0D, 0.0D, windStrength);
        }
        CbcGcGasField.emitForTest(level, center, "chlorine", 0.9F);
        CbcGcGasField.diffuseForTest(level, center);
        return new float[]{
                CbcGcGasField.concentrationForTest(level, center.east(), "chlorine"),
                CbcGcGasField.concentrationForTest(level, center.west(), "chlorine")
        };
    }

    private static Zombie spawnZombie(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, pos);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        return zombie;
    }

    private static ItemStack gasMask() {
        Item mask = BuiltInRegistries.ITEM.get(
                ResourceLocation.parse("createbigcannons:gas_mask"));
        if (mask == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(mask);
    }

    /** Полный сет S.E.V.A. на зомби: шлем, нагрудник, штаны, ботинки. */
    private static void wearFullSeva(Zombie zombie) {
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(CbcGcModItems.SEVA_HELMET.get()));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(CbcGcModItems.SEVA_SUIT.get()));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(CbcGcModItems.SEVA_LEGGINGS.get()));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(CbcGcModItems.SEVA_BOOTS.get()));
    }

    /** Баллон S.E.V.A. с заданным зарядом воздуха. */
    private static ItemStack sevaTank(int air) {
        ItemStack tank = new ItemStack(CbcGcModItems.SEVA_TANK.get());
        tank.set(AllDataComponents.BACKTANK_AIR, air);
        return tank;
    }

    private CbcGcGameTests() {
    }
}
