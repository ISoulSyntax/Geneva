package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.potion.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CbcGcModMobEffects {
    public static final DeferredRegister<MobEffect> REGISTRY = DeferredRegister.create(BuiltInRegistries.MOB_EFFECT, "cbc_gc");
    public static final DeferredHolder<MobEffect,MobEffect> ORGAN_FAILURE=REGISTRY.register("organ_failure",OrganFailureMobEffect::new);

    public static final DeferredHolder<MobEffect, MobEffect> CARBON_MONOXIDE_POISON = REGISTRY.register("carbon_monoxide_poison", CarbonMonoxidePoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> CHLORINE_GAS_POISON = REGISTRY.register("chlorine_gas_poison", ChlorineGasPoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> HYDROGEN_CYANIDE_POISON = REGISTRY.register("hydrogen_cyanide_poison", HydrogenCyanidePoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> CHLOROFORM_POISON = REGISTRY.register("chloroform_poison", ChloroformPoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> AMMONIUM_ACETATE_POISON = REGISTRY.register("ammonium_acetate_poison", AmmoniumAcetatePoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> OXYGEN = REGISTRY.register("oxygen", OxygenMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> NAPALM_SOAKED = REGISTRY.register("napalm_soaked", NapalmSoakedMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> NAPALM_BURNING = REGISTRY.register("napalm_burning", NapalmBurningMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> AMMONIUM_NITRATE_FUEL = REGISTRY.register("ammonium_nitrate_fuel", AmmoniumNitrateFuelMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> CRYSTAL_BLUE_HIGH = REGISTRY.register("crystal_blue_high", CrystalBlueHighMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> CRYSTAL_BLUE_ADDICTION = REGISTRY.register("crystal_blue_addiction", CrystalBlueAddictionMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> MUSTARD_GAS_POISON = REGISTRY.register("mustard_gas_poison", MustardGasPoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> SULFURIC_ACID_SOAKED = REGISTRY.register("sulfuric_acid_soaked", SulfuricAcidSoakedMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> METHANE_POISON = REGISTRY.register("methane_poison", MethanePoisonMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> DETERGENT_SOAKED = REGISTRY.register("detergent_soaked", DetergentSoakedMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> NITROGLYCERIN = REGISTRY.register("nitroglycerin", NitroglycerinMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> PHOSGENE = REGISTRY.register("phosgene", PhosgeneMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> PERACETIC_ACID = REGISTRY.register("peracetic_acid", PeraceticAcidMobEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> CHLORINE_CYANIDE_POISON = REGISTRY.register("chlorine_cyanide_poison", ChlorineCyanidePoisonMobEffect::new);
    // Единственный эффект мода, который не наносит вреда: ацетонпероксид не яд, он просто
    // лежит на одежде и срабатывает от удара.
    public static final DeferredHolder<MobEffect, MobEffect> ACETONE_PEROXIDE = REGISTRY.register("acetone_peroxide", AcetonePeroxideMobEffect::new);
    /**
     * Ожог слизистых от паров серной кислоты. Иконка — ведро серной кислоты.
     */
    public static final DeferredHolder<MobEffect, MobEffect> SULFURIC_ACID_VAPOR =
        REGISTRY.register("sulfuric_acid_vapor", () -> new AcidVaporMobEffect(0xD8D08A));
    /**
     * Ожог слизистых от паров надуксусной кислоты. Иконка — ведро надуксусной кислоты.
     */
    public static final DeferredHolder<MobEffect, MobEffect> PERACETIC_ACID_VAPOR =
        REGISTRY.register("peracetic_acid_vapor", () -> new AcidVaporMobEffect(0x9A8CB8));
}
