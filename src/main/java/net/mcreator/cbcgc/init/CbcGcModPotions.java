package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CbcGcModPotions {
    public static final DeferredRegister<Potion> REGISTRY = 
        DeferredRegister.create(Registries.POTION, CbcGcMod.MODID);

    public static final DeferredHolder<Potion, Potion> CARBON_MONOXIDE_POISON_ITEM = REGISTRY.register(
        "carbon_monoxide_poison_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.CARBON_MONOXIDE_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> CHLORINE_GAS_ITEM = REGISTRY.register(
        "chlorine_gas_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.CHLORINE_GAS_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> HYDROGEN_CYANIDE_ITEM = REGISTRY.register(
        "hydrogen_cyanide_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.HYDROGEN_CYANIDE_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> CHLOROFORM_ITEM = REGISTRY.register(
        "chloroform_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.CHLOROFORM_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> AMMONIUM_ACETATE_ITEM = REGISTRY.register(
        "ammonium_acetate_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.AMMONIUM_ACETATE_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> OXYGEN_ITEM = REGISTRY.register(
        "oxygen_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.OXYGEN, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> NAPALM_ITEM = REGISTRY.register(
        "napalm_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.NAPALM_SOAKED, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> AMMONIUM_NITRATE_FUEL_ITEM = REGISTRY.register(
        "ammonium_nitrate_fuel_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.AMMONIUM_NITRATE_FUEL, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> CRYSTAL_BLUE_ITEM = REGISTRY.register(
        "crystal_blue_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.CRYSTAL_BLUE_HIGH, 600, 1, false, true))
    );

    public static final DeferredHolder<Potion, Potion> ADDICTION_ITEM = REGISTRY.register(
        "addiction_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.CRYSTAL_BLUE_ADDICTION, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> MUSTARD_GAS_ITEM = REGISTRY.register(
        "mustard_gas_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.MUSTARD_GAS_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> SULFURIC_ACID_ITEM = REGISTRY.register(
        "sulfuric_acid_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.SULFURIC_ACID_SOAKED, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> METHANE_ITEM = REGISTRY.register(
        "methane_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.METHANE_POISON, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> DETERGENT_ITEM = REGISTRY.register(
        "detergent_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.DETERGENT_SOAKED, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> NITROGLYCERIN_ITEM = REGISTRY.register(
        "nitroglycerin_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.NITROGLYCERIN, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> PHOSGENE_ITEM = REGISTRY.register(
        "phosgene_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.PHOSGENE, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> PERACETIC_ACID_ITEM = REGISTRY.register(
        "peracetic_acid_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.PERACETIC_ACID, 600, 0, false, true))
    );

    public static final DeferredHolder<Potion, Potion> CHLORINE_CYANIDE_ITEM = REGISTRY.register(
        "chlorine_cyanide_item", 
        () -> new Potion(new MobEffectInstance(CbcGcModMobEffects.CHLORINE_CYANIDE_POISON, 600, 0, false, true))
    );
}
