package net.mcreator.cbcgc.block.entity;

import net.mcreator.cbcgc.create.CbcGcLabDrive;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.bio.CbcGcPathogenStats;
import net.mcreator.cbcgc.bio.CbcGcPathogenType;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.mcreator.cbcgc.menu.WorkbenchSupply;
import net.mcreator.cbcgc.menu.WorkbenchReagent;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * Био-верстак: 4 слота корпуса, результат, 3 реагента и пробирка-приёмник.
 *
 * <p>Module levels are derived from physical items. A persisted operation freezes its outcome at start.
 */
public class CbcGcBioWorkbenchBlockEntity extends com.simibubi.create.content.kinetics.base.KineticBlockEntity implements Container, MenuProvider {

    public static final int CHASSIS_SLOTS = 4;
    public static final int OUTPUT_SLOT = 4;
    // Keep the original three physical holders and receiver indices across saves.
    public static final int REAGENT_FIRST = 5;
    public static final int REAGENT_COUNT = 3;
    public static final int PATHOGEN_TUBE_SLOT = 8;
    public static final int AMINO_SLOT = 9;
    public static final int NUCLEOTIDE_SLOT = 10;
    public static final int MODULE_FIRST = 11;
    /** One non-installable slot preserves the second physical item when both legacy resistances existed. */
    public static final int LEGACY_RECOVERY_SLOT = MODULE_FIRST + CbcGcPathogenModules.MVP.size();
    public static final int CONTAINER_SIZE = LEGACY_RECOVERY_SLOT + 1;

    public static final int DATA_MODULE_COUNT = 0;
    public static final int DATA_THRESHOLD = 1;
    public static final int DATA_CHANCE = 2;
    public static final int DATA_STATUS = 3;
    public static final int DATA_INCUBATION = 4;
    public static final int DATA_REPLICATION = 5;
    public static final int DATA_ENV = 6;
    public static final int DATA_IMMUNE = 7;
    public static final int DATA_DIAG = 8;
    public static final int DATA_DRUG = 9;
    public static final int DATA_MUTATION = 10;
    public static final int DATA_OVERCAP = 11;
    public static final int DATA_MODULES = 12;
    public static final int DATA_PROGRESS = DATA_MODULES + CbcGcPathogenModules.MVP.size();
    public static final int DATA_PROGRESS_TOTAL = DATA_PROGRESS + 1;
    public static final int DATA_RESULT = DATA_PROGRESS + 2;
    public static final int DATA_TYPE = DATA_PROGRESS + 3;
    public static final int DATA_AMINO_COST = DATA_PROGRESS + 4;
    public static final int DATA_NUCLEOTIDE_COST = DATA_PROGRESS + 5;
    public static final int DATA_VALIDATION = DATA_PROGRESS + 6;
    public static final int DATA_COMPATIBILITY_DELTA = DATA_PROGRESS + 7;
    public static final int DATA_HARD_LIMIT = DATA_PROGRESS + 8;
    public static final int DATA_ENTRY_ENV = DATA_PROGRESS + 9;
    public static final int DATA_INCUBATION_ENV = DATA_PROGRESS + 10;
    public static final int DATA_DRIVE = DATA_PROGRESS + 11;
    public static final int DATA_NUCLEOTIDE_UNIT = DATA_PROGRESS + 12;
    public static final int DATA_SIZE = DATA_PROGRESS + 13;

    public static final int STATUS_EMPTY = 0;
    public static final int STATUS_INCOMPLETE = 1;
    public static final int STATUS_READY = 2;
    public static final int STATUS_OVERFLOW = 3;

    public static final int RESULT_NONE = 0;
    public static final int RESULT_SUCCESS = 1;
    public static final int RESULT_FAIL = 2;

    /** 10 секунд при 256 об/мин. */
    public static final int CRAFT_TICKS = 200;

    private final NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
    private final int[] modules = new int[CbcGcPathogenModules.MVP.size()];
    private final SimpleContainerData data = new SimpleContainerData(DATA_SIZE);
    private int craftProgress;
    private double fraction;
    private int craftTotal;
    private int craftResult;
    private boolean crafting;
    private float shaftAngle;
    private UUID craftPlayer;
    private boolean plannedSuccess;
    private long plannedLossMask;
    private String plannedConfig = "";
    private String plannedStrain = "";
    private int upgradeIndex = -1;
    private boolean recoveryParticipatesInCraft, recoveryLostOnFailure;
    private CbcGcPathogenType pathogenType = CbcGcPathogenType.VIRUS;
    private CbcGcPathogenType paidArmType;

    public CbcGcPathogenType paidArmType() {return paidArmType;}

    public CbcGcBioWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(CbcGcBlockEntities.BIO_WORKBENCH.get(), pos, state);
    }

    public ContainerData getData() {
        return data;
    }

    public CbcGcPathogenType getPathogenType() {
        return pathogenType;
    }

    /** Смена типа патогена. Не реализованные типы открывают пустую страницу. */
    public void setPathogenType(int index) {
        if ((level != null && level.isClientSide) || crafting || index < 0 || index >= CbcGcPathogenType.values().length) return;
        pathogenType = CbcGcPathogenType.byIndex(index);
        refreshData();
        setChanged();
    }

    public int[] getModules() {
        return modules.clone();
    }

    /**
     * Идёт ли синтез прямо сейчас. На клиенте значение приходит пакетом блока:
     * рендерер рук ускоряет движение, пока станок работает.
     */
    public boolean isCrafting() {
        return crafting;
    }

    /** Доля выполненного синтеза, 0..1. Нужна рендереру для хода манипулятора. */
    public float getCraftProgressFraction() {
        return getAnimationProgress(0);
    }

    /** Интерполяция только между реальными рабочими тиками: при остановке поза замирает. */
    public float getAnimationProgress(float partialTick) {
        return craftTotal <= 0 ? 0 : (float)Math.min(1, (craftProgress + fraction
                + (crafting ? partialTick*workRate() : 0)) / craftTotal);
    }

    @Override public float calculateStressApplied() {
        return lastStressApplied=CbcGcLabDrive.WORKBENCH.impact;
    }

    private double workRate() {
        return isOverStressed()?0:CbcGcLabDrive.rate(getSpeed());
    }

    private void advance(double rate) {
        fraction+=rate;
        if(fraction>=1) {
            craftProgress++;
            fraction=craftProgress>=craftTotal?0:fraction-1;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide) {
            net.mcreator.cbcgc.client.CbcGcBioWorkbenchSound.update(this);
            shaftAngle = (shaftAngle + getSpeed() * .3F) % 360;
            // Между серверными пакетами идёт тот же рабочий тик, иначе partialTick
            // сбрасывал бы руку назад каждый кадр нового тика. Пакет корректирует позу.
            if (crafting && craftProgress < craftTotal) advance(workRate());
        }
        if (level != null && !level.isClientSide) {
            serverTick(level, worldPosition, getBlockState(), this);
        }
    }

    public float getShaftAngle(float partialTick) { return shaftAngle + getSpeed() * .3F * partialTick; }

    @Override
    protected net.minecraft.world.phys.AABB createRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(2, 0, 2).expandTowards(0, 1.3, 0);
    }

    public int getModuleLevel(int index) {
        return index >= 0 && index < modules.length ? modules[index] : 0;
    }

    public boolean installModule(Player player, int index) {
        if (level == null || level.isClientSide || !stillValid(player)
                || crafting || !pathogenType.implemented() || index < 0 || index >= modules.length
                || !items.get(MODULE_FIRST + index).isEmpty()) return false;
        String id = CbcGcPathogenModules.MVP.get(index).id();
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            var stack = player.getInventory().getItem(i);
            var module = CbcGcModuleItem.data(stack);
            if (module != null && module.moduleId().equals(id)) {
                readPhysicalModules();
                int[] proposed=modules.clone(); proposed[index]=module.level();
                var error=net.mcreator.cbcgc.bio.CbcGcChassisRules.validate(chassisStacks(),proposed,false);
                if(error!=net.mcreator.cbcgc.bio.CbcGcChassisRules.Error.NONE) {
                    player.displayClientMessage(Component.translatable("message.cbc_gc.chassis."+error.name().toLowerCase(java.util.Locale.ROOT)),true);
                    return false;
                }
                items.set(MODULE_FIRST + index, stack.split(1));
                player.getInventory().setChanged(); setChanged(); return true;
            }
        }
        return false;
    }

    /** Install exactly the module held by the menu cursor, never an inventory lookalike. */
    public boolean installCarriedModule(Player player, int index) {
        if (level == null || level.isClientSide || !stillValid(player) || crafting
                || !pathogenType.implemented() || index < 0 || index >= modules.length
                || !items.get(MODULE_FIRST + index).isEmpty()) return false;
        ItemStack carried=player.containerMenu.getCarried();
        var module=CbcGcModuleItem.data(carried);
        if(module==null || !module.moduleId().equals(CbcGcPathogenModules.MVP.get(index).id()))return false;
        readPhysicalModules();
        int[] proposed=modules.clone();
        proposed[index]=module.level();
        var error=net.mcreator.cbcgc.bio.CbcGcChassisRules.validate(chassisStacks(),proposed,false);
        if(error!=net.mcreator.cbcgc.bio.CbcGcChassisRules.Error.NONE) {
            player.displayClientMessage(Component.translatable("message.cbc_gc.chassis."+error.name().toLowerCase(java.util.Locale.ROOT)),true);
            return false;
        }
        items.set(MODULE_FIRST+index,carried.split(1));
        player.containerMenu.broadcastChanges();
        setChanged();
        return true;
    }

    public boolean extractModule(Player player, int index) {
        if (level == null || level.isClientSide || !stillValid(player) || crafting || index < 0 || index >= modules.length) return false;
        var stack = items.get(MODULE_FIRST + index);
        if (stack.isEmpty()) return false;
        items.set(MODULE_FIRST + index, ItemStack.EMPTY);
        player.getInventory().placeItemBackInInventory(stack);
        setChanged(); return true;
    }

    public void clearModules(Player player) {
        if (crafting) return;
        for (int i = 0; i < modules.length; i++) extractModule(player,i);
        returnLegacyRecovery(player);
    }

    private void returnLegacyRecovery(Player player) {
        if (crafting || player.level().isClientSide) return;
        if(items.get(LEGACY_RECOVERY_SLOT).isEmpty())return;
        var recovered = items.get(LEGACY_RECOVERY_SLOT);
        items.set(LEGACY_RECOVERY_SLOT, ItemStack.EMPTY);
        player.getInventory().placeItemBackInInventory(recovered);
        recoveryParticipatesInCraft = recoveryLostOnFailure = false;
        setChanged();
    }

    private void readPhysicalModules() {
        for (int i = 0; i < modules.length; i++) {
            var module = CbcGcModuleItem.data(items.get(MODULE_FIRST + i));
            modules[i] = module != null && module.moduleId().equals(CbcGcPathogenModules.MVP.get(i).id()) ? module.level() : 0;
        }
    }
    private ItemStack[] chassisStacks() {
        return new ItemStack[]{items.get(0),items.get(1),items.get(2),items.get(3)};
    }

    public void refreshData() {
        if (level != null && level.isClientSide) {
            return;
        }
        readPhysicalModules();
        ItemStack[] chassis = new ItemStack[CHASSIS_SLOTS];
        for (int i = 0; i < CHASSIS_SLOTS; i++) {
            chassis[i] = items.get(i);
        }
        CbcGcPathogenStats.Stats stats = CbcGcPathogenStats.calculate(chassis, modules);
        data.set(DATA_MODULE_COUNT, stats.moduleCount());
        data.set(DATA_THRESHOLD, stats.moduleThreshold());
        data.set(DATA_CHANCE, stats.craftChance());
        data.set(DATA_INCUBATION, stats.incubationMinutes());
        data.set(DATA_REPLICATION, (int) Math.round(stats.replication() * 100.0));
        data.set(DATA_ENV, stats.environmentStability());
        data.set(DATA_IMMUNE, stats.immuneStealth());
        data.set(DATA_DIAG, stats.diagnosticStealth());
        data.set(DATA_DRUG, stats.drugResistance());
        data.set(DATA_MUTATION, (int) Math.round(stats.mutationPerHour() * 100.0));
        data.set(DATA_OVERCAP, stats.overCapPenalty());
        data.set(DATA_VALIDATION,stats.validationError().ordinal());
        data.set(DATA_COMPATIBILITY_DELTA,stats.compatibilityDelta());
        data.set(DATA_HARD_LIMIT,stats.hardModuleLimit());
        data.set(DATA_ENTRY_ENV,stats.entryEnvironmentStability());
        data.set(DATA_INCUBATION_ENV,stats.incubationEnvironmentStability());
        for (int i = 0; i < modules.length; i++) {
            data.set(DATA_MODULES + i, modules[i]);
        }
        data.set(DATA_PROGRESS, craftProgress);
        data.set(DATA_PROGRESS_TOTAL, craftTotal);
        data.set(DATA_RESULT, craftResult);
        data.set(DATA_TYPE, pathogenType.index());
        data.set(DATA_AMINO_COST, net.mcreator.cbcgc.config.CbcGcBioConfig.assemblyAminoCost());
        data.set(DATA_NUCLEOTIDE_COST, net.mcreator.cbcgc.config.CbcGcBioConfig.assemblyNucleotideCost(stats.moduleCount()));
        data.set(DATA_NUCLEOTIDE_UNIT, net.mcreator.cbcgc.config.CbcGcBioConfig.assemblyNucleotideCost(1));
        data.set(DATA_STATUS, status());
    }

    private int status() {
        for (int i = 0; i < CHASSIS_SLOTS; i++) {
            if (!(items.get(i).getItem() instanceof CbcGcChassisItem chassis) || chassis.getSlotType().ordinal() != i) {
                return STATUS_INCOMPLETE;
            }
        }
        int modules = 0;
        for (int level : this.modules) {
            if (level > 0) {
                modules++;
            }
        }
        if (modules == 0) {
            return STATUS_EMPTY;
        }
        for (int i = 0; i < this.modules.length; i++) {
            if (!items.get(MODULE_FIRST+i).isEmpty() && this.modules[i] == 0) return STATUS_INCOMPLETE;
        }
        if (data.get(DATA_CHANCE) <= 0) return STATUS_INCOMPLETE;
        return data.get(DATA_OVERCAP) > 0 ? STATUS_OVERFLOW : STATUS_READY;
    }

    /**
     * Запуск создания: ресурсы списываются сразу, прогресс — как у печки.
     * Outcome and individual losses are rolled once, before saving the active operation.
     */
    public void startCreate(ServerPlayer player) {
        if (level == null || level.isClientSide || crafting || !stillValid(player) || !pathogenType.implemented()) {
            return;
        }
        refreshData();
        var error=net.mcreator.cbcgc.bio.CbcGcChassisRules.validate(chassisStacks(),modules,true);
        if(error!=net.mcreator.cbcgc.bio.CbcGcChassisRules.Error.NONE) {
            player.displayClientMessage(Component.translatable("message.cbc_gc.chassis."+error.name().toLowerCase(java.util.Locale.ROOT)),true);
            return;
        }
        if (!items.get(OUTPUT_SLOT).isEmpty()) {
            craftResult = RESULT_FAIL;
            refreshData();
            setChanged();
            player.displayClientMessage(Component.translatable("message.cbc_gc.bio_workbench.output_full"), true);
            return;
        }
        if (status() != STATUS_READY && status() != STATUS_OVERFLOW) {
            craftResult = RESULT_FAIL;
            refreshData();
            setChanged();
            player.displayClientMessage(Component.translatable("message.cbc_gc.bio_workbench.invalid"), true);
            return;
        }
        for(var supply:WorkbenchSupply.values()) {
            var stack=items.get(supply.slot);
            if(!supply.satisfied(stack,data)) {
                player.displayClientMessage(Component.translatable("screen.cbc_gc.supply."+supply.key)
                        .append(": "+supply.available(stack)+"/"+supply.required(data)),true);
                return;
            }
        }
        var reagents=WorkbenchReagent.forType(pathogenType);
        for(int i=0;i<REAGENT_COUNT;i++) {
            if(!reagents.get(i).accepts(items.get(REAGENT_FIRST+i))) {
                player.displayClientMessage(reagents.get(i).requirement(i),true);
                return;
            }
        }
        var amino = CbcGcBioKitItem.kit(items.get(AMINO_SLOT), CbcGcBioKitItem.Kind.AMINO);
        var nucleotide = CbcGcBioKitItem.kit(items.get(NUCLEOTIDE_SLOT), CbcGcBioKitItem.Kind.NUCLEOTIDE);

        plannedConfig = buildConfigString();
        upgradeIndex = -1;
        plannedStrain = UUID.randomUUID().toString();
        plannedSuccess = level.random.nextInt(100) < data.get(DATA_CHANCE);
        plannedLossMask = 0;
        if (!plannedSuccess) {
            for (int i = 0; i < CHASSIS_SLOTS; i++) if (amino.quality().loses(level.random)) plannedLossMask |= 1L << i;
            for (int i = 0; i < modules.length; i++) {
                if (modules[i] > 0 && nucleotide.quality().loses(level.random)) plannedLossMask |= 1L << (CHASSIS_SLOTS+i);
            }
        }
        items.get(AMINO_SLOT).shrink(WorkbenchSupply.AMINO.required(data));
        items.get(NUCLEOTIDE_SLOT).shrink(WorkbenchSupply.NUCLEOTIDE.required(data));
        paidArmType=pathogenType;
        for(int i=0;i<REAGENT_COUNT;i++)
            net.mcreator.cbcgc.item.CbcGcTestTubeItem.handler(items.get(REAGENT_FIRST+i))
                    .drain(WorkbenchReagent.AMOUNT,net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);

        crafting = true;
        fraction = 0;
        craftProgress = 0;
        craftTotal = CRAFT_TICKS;
        craftResult = RESULT_NONE;
        craftPlayer = player.getUUID();
        setChanged();
        player.displayClientMessage(Component.translatable("message.cbc_gc.bio_workbench.started"), true);
    }

    /** Upgrade an installed physical module. Costs are provisional: current level kits, no duplicate required. */
    public void startUpgrade(ServerPlayer player, int index) {
        if (level == null || level.isClientSide || crafting || !stillValid(player)
                || index < 0 || index >= modules.length) return;
        var module = CbcGcModuleItem.data(items.get(MODULE_FIRST+index));
        var kit = CbcGcBioKitItem.kit(items.get(NUCLEOTIDE_SLOT),CbcGcBioKitItem.Kind.NUCLEOTIDE);
        if (module == null || !module.moduleId().equals(CbcGcPathogenModules.MVP.get(index).id())
                || module.level() >= 5 || kit == null) return;
        int cost = net.mcreator.cbcgc.config.CbcGcBioConfig.upgradeCost(module.level());
        if (items.get(NUCLEOTIDE_SLOT).getCount() < cost) return;
        upgradeIndex = index;
        plannedSuccess = level.random.nextInt(100) < net.mcreator.cbcgc.bio.CbcGcBioQuality.upgradeChance(module.level());
        plannedLossMask = !plannedSuccess && kit.quality().loses(level.random) ? 1 : 0;
        plannedConfig = "upgrade";
        plannedStrain = UUID.randomUUID().toString();
        items.get(NUCLEOTIDE_SLOT).shrink(cost);
        craftPlayer = player.getUUID();
        fraction = 0;
        craftProgress = 0; craftTotal = CRAFT_TICKS; craftResult = RESULT_NONE; crafting = true;
        setChanged();
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos,
                                  BlockState state, CbcGcBioWorkbenchBlockEntity workbench) {
        workbench.tickWorkspace();
        workbench.data.set(DATA_DRIVE,CbcGcLabDrive.signal(workbench.getSpeed(),workbench.isOverStressed()));
        double rate=workbench.workRate();
        if (!workbench.crafting || rate==0) return;
        workbench.advance(rate);
        if (workbench.craftProgress >= workbench.craftTotal) {
            workbench.finishCraft();
        } else {
            workbench.progressChanged();
        }
    }

    private void progressChanged() {
        // Menus broadcast their data slots every tick. Only correct the external animation once a second.
        data.set(DATA_PROGRESS,craftProgress);
        super.setChanged();
        if(level!=null && level.getGameTime()%20==0)syncBlock();
    }

    private void finishCraft() {
        if (upgradeIndex >= 0) {
            var stack = items.get(MODULE_FIRST+upgradeIndex);
            var module = CbcGcModuleItem.data(stack);
            if (module != null) {
                if (plannedSuccess) stack.set(CbcGcModDataComponents.PATHOGEN_MODULE.get(),
                        new net.mcreator.cbcgc.bio.CbcGcModuleData(module.moduleId(),Math.min(5,module.level()+1),
                                module.sourceMob(),module.unique(),module.dataVersion()));
                else if (plannedLossMask != 0) items.set(MODULE_FIRST+upgradeIndex,ItemStack.EMPTY);
            }
            crafting = false; craftProgress = craftTotal;
            craftResult = plannedSuccess ? RESULT_SUCCESS : RESULT_FAIL;
            upgradeIndex = -1; plannedConfig = ""; plannedStrain = ""; plannedSuccess = false; plannedLossMask = 0; craftPlayer = null;
            setChanged();
            return;
        }
        crafting = false;
        craftProgress = craftTotal;
        int chance = data.get(DATA_CHANCE);
        boolean success = plannedSuccess;

        ServerPlayer player = null;
        if (level != null && level.getServer() != null && craftPlayer != null) {
            player = level.getServer().getPlayerList().getPlayer(craftPlayer);
        }

        if (success) {
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.mcreator.cbcgc.bio.CbcGcImmuneData.get(serverLevel)
                        .registerNewStrain(UUID.fromString(plannedStrain));
            }
            ItemStack pathogen = items.get(PATHOGEN_TUBE_SLOT).copyWithCount(1);
            items.set(PATHOGEN_TUBE_SLOT, ItemStack.EMPTY);
            pathogen.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 1);
            pathogen.set(CbcGcModDataComponents.STRAIN_ID.get(), plannedStrain);
            pathogen.set(CbcGcModDataComponents.PATHOGEN_CONFIG.get(), plannedConfig);
            if (items.get(OUTPUT_SLOT).isEmpty()) {
                items.set(OUTPUT_SLOT, pathogen);
            } else if (player != null) {
                player.getInventory().placeItemBackInInventory(pathogen);
                player.displayClientMessage(Component.translatable("message.cbc_gc.bio_workbench.created"), true);
            } else if (level != null) {
                Block.popResource(level, worldPosition, pathogen);
            }
            craftResult = RESULT_SUCCESS;
        } else {
            paidArmType=null;
            craftResult = RESULT_FAIL;
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.cbc_gc.bio_workbench.failed", chance), true);
            }
        }
        for (int i = 0; i < CHASSIS_SLOTS; i++) {
            if (success || (plannedLossMask & (1L << i)) != 0) items.set(i,ItemStack.EMPTY);
        }
        for (int i = 0; i < modules.length; i++) {
            if (success || (plannedLossMask & (1L << (CHASSIS_SLOTS+i))) != 0) items.set(MODULE_FIRST+i,ItemStack.EMPTY);
        }
        if (recoveryParticipatesInCraft && (success || recoveryLostOnFailure)) items.set(LEGACY_RECOVERY_SLOT, ItemStack.EMPTY);
        recoveryParticipatesInCraft = recoveryLostOnFailure = false;
        plannedConfig = ""; plannedStrain = ""; plannedLossMask = 0; plannedSuccess = false;
        craftPlayer = null;
        setChanged();
        if (level != null) {
            level.playSound(null,worldPosition,CbcGcModSounds.BIO_WORKBENCH_COMPLETE.get(),
                    SoundSource.BLOCKS,.9F,1);
        }
    }

    private String buildConfigString() {
        StringBuilder builder = new StringBuilder("chassis=");
        for (int i = 0; i < CHASSIS_SLOTS; i++) {
            if (i > 0) {
                builder.append(',');
            }
            ItemStack stack = items.get(i);
            if (stack.getItem() instanceof CbcGcChassisItem chassis) {
                builder.append(chassis.getSlotType().name().toLowerCase(java.util.Locale.ROOT)).append(':').append(chassis.getVariant());
            }
        }
        builder.append(";modules=");
        boolean first = true;
        for (int i = 0; i < modules.length; i++) {
            if (modules[i] <= 0) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            first = false;
            builder.append(CbcGcPathogenModules.MVP.get(i).id()).append(':').append(modules[i]);
        }
        return builder.toString();
    }

    private void onOutputTaken() {
        if (level != null && level.isClientSide) {
            return;
        }
        if (craftResult != RESULT_SUCCESS) {
            return;
        }
        craftResult = RESULT_NONE;
        paidArmType=null;
        fraction = 0;
        craftProgress = 0;
        craftTotal = 0;
        setChanged();
    }

    /** Обновление внешнего рендера даже при закрытом экране. */
    private void syncBlock() {
        if (level == null || level.isClientSide) {
            return;
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public int getContainerSize() {
        return CONTAINER_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (crafting) return ItemStack.EMPTY;
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            refreshData();
            setChanged();
        }
        if (slot == OUTPUT_SLOT && items.get(OUTPUT_SLOT).isEmpty()) {
            onOutputTaken();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (crafting) return ItemStack.EMPTY;
        ItemStack result = ContainerHelper.takeItem(items, slot);
        if (slot == OUTPUT_SLOT && items.get(OUTPUT_SLOT).isEmpty()) {
            onOutputTaken();
        } else {
            refreshData();
        }
        return result;
    }

    @Override
    public boolean canPlaceItem(int slot,ItemStack stack) {
        if(crafting)return false;
        if(slot>=REAGENT_FIRST && slot<PATHOGEN_TUBE_SLOT)
            return WorkbenchReagent.forType(pathogenType).get(slot-REAGENT_FIRST).accepts(stack);
        if(slot>=0 && slot<CHASSIS_SLOTS)return stack.getItem() instanceof CbcGcChassisItem chassis
                && chassis.getSlotType().ordinal()==slot;
        for(var supply:WorkbenchSupply.values())if(slot==supply.slot)return supply.accepts(stack);
        return false;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (crafting || slot < 0 || slot >= items.size()) {
            return;
        }
        items.set(slot, stack);
        int max = slot == AMINO_SLOT || slot == NUCLEOTIDE_SLOT ? 64 : 1;
        if (stack.getCount() > max) {
            stack.setCount(max);
        }
        refreshData();
        setChanged();
        if (slot == OUTPUT_SLOT && stack.isEmpty()) {
            onOutputTaken();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        if (crafting) return;
        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }
        refreshData();
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 64;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.cbc_gc.bio_workbench");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        returnLegacyRecovery(player);
        refreshData();
        return new CbcGcBioWorkbenchMenu(containerId, inventory, this);
    }

    private final net.mcreator.cbcgc.menu.WorkbenchWorkspace workspace=new net.mcreator.cbcgc.menu.WorkbenchWorkspace();
    private long lastWorkspaceTick=Long.MIN_VALUE;
    private boolean[] lastWorkspacePresence;
    public net.mcreator.cbcgc.menu.WorkbenchWorkspace workspace(){return workspace;}
    public void tickWorkspace() {
        if(level==null || level.isClientSide)return;
        boolean[] present=new boolean[net.mcreator.cbcgc.menu.ModuleConnectionRules.COUNT];
        for(int i=0;i<present.length;i++)present[i]=!items.get(MODULE_FIRST+i).isEmpty();
        if(lastWorkspaceTick==level.getGameTime() && java.util.Arrays.equals(lastWorkspacePresence,present))return;
        lastWorkspaceTick=level.getGameTime();lastWorkspacePresence=present.clone();
        long old=workspace.revision();
        workspace.tick(present,level.getGameTime(),id->{
            var player=level.getPlayerByUUID(id);
            return player!=null && player.containerMenu instanceof CbcGcBioWorkbenchMenu menu
                    && menu.getBlockEntity()==this && menu.stillValid(player);
        });
        if(workspace.revision()!=old)setChanged();
    }

    @Override
    protected void write(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("LabFraction",fraction);
        if(paidArmType!=null)tag.putString("PaidArmType",paidArmType.name());
        if(clientPacket) {
            var visible=NonNullList.withSize(PATHOGEN_TUBE_SLOT+1,ItemStack.EMPTY);
            for(int i=OUTPUT_SLOT;i<=PATHOGEN_TUBE_SLOT;i++) {
                var tube=items.get(i);
                if(!tube.is(CbcGcModItems.TEST_TUBE))continue;
                var glass=new ItemStack(CbcGcModItems.TEST_TUBE.get());
                var fluid=tube.get(CbcGcModDataComponents.TUBE_FLUID.get());
                if(fluid!=null)glass.set(CbcGcModDataComponents.TUBE_FLUID.get(),fluid);
                visible.set(i,glass);
            }
            ContainerHelper.saveAllItems(tag,visible,registries);
            tag.putInt("PhysicalBioVersion",2);
            tag.putBoolean("Crafting",crafting);
            tag.putInt("CraftProgress",craftProgress);
            tag.putInt("CraftTotal",craftTotal);
            return;
        }
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putIntArray("WorkspacePositions",workspace.positions());
        tag.putString("WorkspaceLinks",workspace.graph.saveState());
        tag.putInt("PhysicalBioVersion", 2);
        tag.putBoolean("RecoveryParticipatesInCraft", recoveryParticipatesInCraft);
        tag.putBoolean("RecoveryLostOnFailure", recoveryLostOnFailure);
        tag.putBoolean("Crafting", crafting);
        tag.putBoolean("PlannedSuccess", plannedSuccess);
        tag.putLong("PlannedLossMask", plannedLossMask);
        tag.putString("PlannedConfig", plannedConfig);
        tag.putString("PlannedStrain", plannedStrain);
        tag.putInt("UpgradeIndex",upgradeIndex);
        tag.putInt("CraftProgress", craftProgress);
        tag.putInt("CraftTotal", craftTotal);
        tag.putInt("CraftResult", craftResult);
        tag.putString("PathogenType", pathogenType.name());
        if (craftPlayer != null) {
            tag.putString("CraftPlayer", craftPlayer.toString());
        }
    }

    @Override
    protected void read(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }
        ContainerHelper.loadAllItems(tag, items, registries);
        if(!clientPacket && tag.contains("WorkspacePositions")) {
            workspace.restore(tag.getIntArray("WorkspacePositions"),tag.getString("WorkspaceLinks"));
            lastWorkspaceTick=Long.MIN_VALUE;lastWorkspacePresence=null;
        }
        int version = tag.getInt("PhysicalBioVersion");
        craftTotal = version >= 1 ? Math.max(0,Math.min(CRAFT_TICKS,tag.getInt("CraftTotal"))) : 0;
        craftProgress = Math.max(0,Math.min(craftTotal,tag.getInt("CraftProgress")));
        fraction=tag.getDouble("LabFraction");
        paidArmType=null;
        if(tag.contains("PaidArmType")) {
            for(var type:CbcGcPathogenType.values())
                if(type.name().equals(tag.getString("PaidArmType")))paidArmType=type;
        }
        if(!(fraction>=0 && fraction<1) || craftProgress>=craftTotal)fraction=0;
        if(clientPacket) {
            crafting=tag.getBoolean("Crafting");
            return;
        }
        craftResult = tag.getInt("CraftResult");
        plannedSuccess = tag.getBoolean("PlannedSuccess");
        // NumericTag conversion also reads the older int key without rerolling an active operation.
        plannedLossMask = tag.getLong("PlannedLossMask");
        plannedConfig = tag.getString("PlannedConfig");
        plannedStrain = tag.getString("PlannedStrain");
        upgradeIndex = tag.contains("UpgradeIndex") ? tag.getInt("UpgradeIndex") : -1;
        try {
            pathogenType = CbcGcPathogenType.valueOf(tag.getString("PathogenType"));
        } catch (IllegalArgumentException ignored) {
            // Пустая или неизвестная строка — старый мир без типа: считаем вирусом.
            pathogenType = CbcGcPathogenType.VIRUS;
        }
        craftPlayer = null;
        String playerTag = tag.getString("CraftPlayer");
        if (!playerTag.isEmpty()) {
            try {
                craftPlayer = UUID.fromString(playerTag);
            } catch (IllegalArgumentException ignored) {
                craftPlayer = null;
            }
        }
        crafting = version >= 1 && tag.getBoolean("Crafting")
                && craftTotal > 0 && craftProgress < craftTotal && craftResult == RESULT_NONE
                && !plannedConfig.isEmpty() && !plannedStrain.isEmpty();
        recoveryParticipatesInCraft = tag.getBoolean("RecoveryParticipatesInCraft");
        recoveryLostOnFailure = tag.getBoolean("RecoveryLostOnFailure");
        if (version < 2) migrateLegacyModules();
        if (upgradeIndex < -1 || upgradeIndex >= modules.length) upgradeIndex = -1;
        refreshData();
    }

    private void migrateLegacyModules() {
        int removed = CbcGcPathogenModules.LEGACY_CHEMICAL_INDEX;
        int antiseptic = CbcGcPathogenModules.indexOf("antiseptic_resistance");
        var chemicalItem = items.get(MODULE_FIRST + removed);
        var antisepticItem = items.get(MODULE_FIRST + antiseptic);
        // Keep the paid upgrade's exact target; otherwise install the stronger level and return the other item.
        var chemicalData = CbcGcModuleItem.data(chemicalItem);
        var antisepticData = CbcGcModuleItem.data(antisepticItem);
        boolean useChemical = !chemicalItem.isEmpty() && (antisepticItem.isEmpty()
                || (crafting && upgradeIndex == removed)
                || (!(crafting && upgradeIndex == antiseptic) && chemicalData != null
                    && antisepticData != null && chemicalData.level() > antisepticData.level()));
        long oldMask = plannedLossMask;
        for (int oldIndex = removed + 1; oldIndex <= modules.length; oldIndex++)
            items.set(MODULE_FIRST + oldIndex - 1, items.get(MODULE_FIRST + oldIndex));
        items.set(MODULE_FIRST + antiseptic, useChemical ? chemicalItem : antisepticItem);
        items.set(LEGACY_RECOVERY_SLOT, useChemical ? antisepticItem : chemicalItem);
        recoveryParticipatesInCraft = crafting && upgradeIndex < 0 && !items.get(LEGACY_RECOVERY_SLOT).isEmpty();
        int recoveredIndex = useChemical ? antiseptic : removed;
        recoveryLostOnFailure = recoveryParticipatesInCraft && (oldMask & (1L << (CHASSIS_SLOTS + recoveredIndex))) != 0;
        if (upgradeIndex < 0) {
            plannedLossMask = oldMask & ((1L << CHASSIS_SLOTS) - 1);
            for (int oldIndex = 0; oldIndex <= modules.length; oldIndex++) {
                if (oldIndex == (useChemical ? antiseptic : removed)) continue;
                if ((oldMask & (1L << (CHASSIS_SLOTS + oldIndex))) != 0)
                    plannedLossMask |= 1L << (CHASSIS_SLOTS + CbcGcPathogenModules.migrateLegacyIndex(oldIndex));
            }
        } // Upgrade loss is only a boolean; its existing nonzero marker must not be remapped away.
        if (upgradeIndex >= 0) upgradeIndex = CbcGcPathogenModules.migrateLegacyIndex(upgradeIndex);
        plannedConfig = net.mcreator.cbcgc.bio.CbcGcPathogenBlueprint.parse(plannedConfig)
                .map(net.mcreator.cbcgc.bio.CbcGcPathogenBlueprint::config).orElse(plannedConfig);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide) {
            refreshData();
            syncBlock();
        }
    }
}
