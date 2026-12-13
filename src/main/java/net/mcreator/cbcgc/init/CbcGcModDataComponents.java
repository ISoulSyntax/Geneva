package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcInjection;
import net.mcreator.cbcgc.bio.CbcGcImmuneDose;
import net.mcreator.cbcgc.gasmask.CbcGcInstalledFilter;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Компоненты данных мода.
 *
 * <p>Пока один: фильтр, вставленный в противогаз. Он лежит на стеке чужого предмета
 * ({@code createbigcannons:gas_mask}), поэтому хранить состояние больше негде.
 */
public final class CbcGcModDataComponents {

    public static final DeferredRegister<DataComponentType<?>> REGISTRY =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, CbcGcMod.MODID);
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<Integer>> TABLETS_LEFT =
        REGISTRY.register("tablets_left",()->DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(1,net.mcreator.cbcgc.item.CbcGcTreatmentItem.CAPACITY))
            .networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<CbcGcInjection>> INJECTION =
        REGISTRY.register("injection",()->DataComponentType.<CbcGcInjection>builder()
            .persistent(CbcGcInjection.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(CbcGcInjection.CODEC)).build());
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<CbcGcImmuneDose>> IMMUNE_DOSE =
        REGISTRY.register("immune_dose",()->DataComponentType.<CbcGcImmuneDose>builder()
            .persistent(CbcGcImmuneDose.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(CbcGcImmuneDose.CODEC)).build());
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>> BIO_TRACES=traces("bio_traces");
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>> SYRINGE_CONTENTS=traces("syringe_contents");
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>> DIRTY_NEEDLE=traces("dirty_needle");
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>> TUBE_CONTENTS=traces("tube_contents");
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>> TUBE_RESIDUE=traces("tube_residue");
    private static DeferredHolder<DataComponentType<?>,DataComponentType<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>> traces(String id) {
        var codec=net.mcreator.cbcgc.bio.CbcGcBioTrace.LIST_CODEC;
        return REGISTRY.register(id,()->DataComponentType.<java.util.List<net.mcreator.cbcgc.bio.CbcGcBioTrace>>builder()
                .persistent(codec).networkSynchronized(ByteBufCodecs.fromCodec(codec)).build());
    }
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.mcreator.cbcgc.bio.CbcGcModuleData>> PATHOGEN_MODULE =
        REGISTRY.register("pathogen_module", () -> DataComponentType.<net.mcreator.cbcgc.bio.CbcGcModuleData>builder()
            .persistent(net.mcreator.cbcgc.bio.CbcGcModuleData.CODEC)
            .networkSynchronized(net.mcreator.cbcgc.bio.CbcGcModuleData.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>,DataComponentType<net.mcreator.cbcgc.bio.CbcGcBloodSample>> BLOOD_SAMPLE =
        REGISTRY.register("blood_sample",()->DataComponentType.<net.mcreator.cbcgc.bio.CbcGcBloodSample>builder()
            .persistent(net.mcreator.cbcgc.bio.CbcGcBloodSample.CODEC)
            .networkSynchronized(net.mcreator.cbcgc.bio.CbcGcBloodSample.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> FLAMETHROWER_FUEL =
        REGISTRY.register("flamethrower_fuel", () -> DataComponentType.<net.neoforged.neoforge.fluids.SimpleFluidContent>builder()
            .persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC)
            .networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FLAMETHROWER_HEAT =
        REGISTRY.register("flamethrower_heat", () -> DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(0,160)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** Неизменяемая копия жидкости: снимки слотов и клиент видят изменения содержимого. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> TUBE_FLUID =
        REGISTRY.register("tube_fluid", () -> DataComponentType.<net.neoforged.neoforge.fluids.SimpleFluidContent>builder()
            .persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC)
            .networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC)
            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CbcGcInstalledFilter>> INSTALLED_FILTER =
        REGISTRY.register("installed_filter", () -> DataComponentType.<CbcGcInstalledFilter>builder()
            .persistent(CbcGcInstalledFilter.CODEC)
            .networkSynchronized(CbcGcInstalledFilter.STREAM_CODEC)
            .build());

    /** Радиус газоанализатора: 4/8/16/32 блока, хранится на самом предмете. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ANALYZER_RADIUS =
        REGISTRY.register("analyzer_radius", () -> DataComponentType.<Integer>builder()
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
            .build());

    /** Идентификатор штамма в готовой пробе. Скрытые коды сюда не кладутся. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> STRAIN_ID =
        REGISTRY.register("strain_id", () -> DataComponentType.<String>builder()
            .persistent(Codec.STRING)
            .networkSynchronized(ByteBufCodecs.STRING_UTF8)
            .build());

    /** Публичная конфигурация готового штамма (шасси + модули), без скрытых кодов. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PATHOGEN_CONFIG =
        REGISTRY.register("pathogen_config", () -> DataComponentType.<String>builder()
            .persistent(Codec.STRING)
            .networkSynchronized(ByteBufCodecs.STRING_UTF8)
            .build());

    private CbcGcModDataComponents() {
    }
}
