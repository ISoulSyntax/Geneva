package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.world.features.ores.BauxiteOreFeature;
import net.mcreator.cbcgc.world.features.ores.DeepslateBauxiteOreFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CbcGcModFeatures {
    public static final DeferredRegister<Feature<?>> REGISTRY = DeferredRegister.create(Registries.FEATURE, "cbc_gc");

    public static final DeferredHolder<Feature<?>, Feature<?>> BAUXITE_ORE = REGISTRY.register("bauxite_ore", BauxiteOreFeature::new);
    public static final DeferredHolder<Feature<?>, Feature<?>> DEEPSLATE_BAUXITE_ORE = REGISTRY.register("deepslate_bauxite_ore", DeepslateBauxiteOreFeature::new);
}