package net.mcreator.cbcgc.create;

import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Регистрация блочных сущностей чаши и миксера.
 */
public final class CbcGcBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> REGISTRY =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "cbc_gc");
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<net.mcreator.cbcgc.block.entity.CbcGcMolecularAnalyzerBlockEntity>> MOLECULAR_ANALYZER=
            REGISTRY.register("molecular_analyzer",()->BlockEntityType.Builder.of(net.mcreator.cbcgc.block.entity.CbcGcMolecularAnalyzerBlockEntity::new,
                    CbcGcModBlocks.MOLECULAR_ANALYZER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<net.mcreator.cbcgc.block.entity.CbcGcReferenceStationBlockEntity>> REFERENCE_STATION=
            REGISTRY.register("reference_station",()->BlockEntityType.Builder.of(net.mcreator.cbcgc.block.entity.CbcGcReferenceStationBlockEntity::new,
                    CbcGcModBlocks.REFERENCE_STATION.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity>> UV_LAMP=
            REGISTRY.register("uv_lamp",()->BlockEntityType.Builder.of(net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity::new,CbcGcModBlocks.UV_LAMP.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<net.mcreator.cbcgc.block.entity.CbcGcBloodAnalyzerBlockEntity>> BLOOD_ANALYZER =
            REGISTRY.register("blood_analyzer",()->BlockEntityType.Builder.of(net.mcreator.cbcgc.block.entity.CbcGcBloodAnalyzerBlockEntity::new,
                    CbcGcModBlocks.BLOOD_ANALYZER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<net.mcreator.cbcgc.block.entity.CbcGcMedicalAnalyzerBlockEntity>> MEDICAL_ANALYZER =
            REGISTRY.register("medical_analyzer",()->BlockEntityType.Builder.of(net.mcreator.cbcgc.block.entity.CbcGcMedicalAnalyzerBlockEntity::new,
                    CbcGcModBlocks.MEDICAL_ANALYZER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity>> FLAME_STAND =
            REGISTRY.register("flame_stand",()->BlockEntityType.Builder.of(net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity::new,
                    CbcGcModBlocks.FLAME_STAND.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AluminumBasinBlockEntity>> ALUMINUM_BASIN =
            REGISTRY.register("aluminum_basin", () -> BlockEntityType.Builder
                    .of(AluminumBasinBlockEntity::new, CbcGcModBlocks.ALUMINUM_BASIN.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AluminumMixerBlockEntity>> ALUMINUM_MIXER =
            REGISTRY.register("aluminum_mixer", () -> BlockEntityType.Builder
                    .of(AluminumMixerBlockEntity::new, CbcGcModBlocks.ALUMINUM_MIXER.get())
                    .build(null));

    /**
     * Баллон S.E.V.A. Свой тип обязателен по двум причинам: родительский
     * {@code BacktankBlockEntity} жёстко возвращает имя медного баллона Create, а
     * {@code BacktankBlock.useItemOn} снимает баллон в слот нагрудника, наш же живёт
     * в curios-слоте спины. Капабилити не нужны: баллон ничего не хранит, только
     * накачивается от вращения.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CbcGcSevaTankBlockEntity>> SEVA_TANK =
            REGISTRY.register("seva_tank", () -> BlockEntityType.Builder
                    // Поставщик NeoForge отдаёт только позицию и состояние; тип сущности
                    // конструктор Create-родителя требует первым аргументом, поэтому берём
                    // свой же зарегистрированный тип (лямбда выполнится уже после регистрации).
                    .of((pos, state) -> new CbcGcSevaTankBlockEntity(
                                    CbcGcBlockEntities.SEVA_TANK.get(), pos, state),
                            CbcGcModBlocks.SEVA_TANK.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CbcGcBioWorkbenchBlockEntity>> BIO_WORKBENCH =
            REGISTRY.register("bio_workbench", () -> BlockEntityType.Builder
                    .of(CbcGcBioWorkbenchBlockEntity::new, CbcGcModBlocks.BIO_WORKBENCH.get(), CbcGcModBlocks.BIO_WORKBENCH_WIDE.get())
                    .build(null));

    /**
     * Точная копия того, что Create делает для своей чаши, но для нашего типа сущности.
     * Без неё {@code level.getCapability(FluidHandler.BLOCK, ...)} вернёт {@code null},
     * миксер не увидит содержимое чаши и рецепты перестанут находиться.
     *
     * <p>Событие приходит по шине мода, подписка ставится в конструкторе {@code CbcGcMod}.
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ALUMINUM_BASIN.get(),
                (be, side) -> be.getBasinItemCapability());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ALUMINUM_BASIN.get(),
                (be, side) -> be.getBasinFluidCapability());
    }

    private CbcGcBlockEntities() {
    }
}
