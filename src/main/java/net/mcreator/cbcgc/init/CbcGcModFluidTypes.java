package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.fluid.types.*;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class CbcGcModFluidTypes {
    public static final DeferredRegister<FluidType> REGISTRY = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, "cbc_gc");
    public static final DeferredHolder<FluidType,FluidType> FILTERED_WATER_TYPE=REGISTRY.register("filtered_water",FilteredWaterFluidType::new);
    public static final DeferredHolder<FluidType,FluidType> STARCH_PASTE_TYPE=REGISTRY.register("starch_paste",()->new PharmaFluidType("starch_paste",3000));
    public static final DeferredHolder<FluidType,FluidType> COATING_SOLUTION_TYPE=REGISTRY.register("coating_solution",()->new PharmaFluidType("coating_solution",1400));
    public static final DeferredHolder<FluidType,FluidType> TRANEXAMIC_ACID_SOLUTION_TYPE=REGISTRY.register("tranexamic_acid_solution",()->new PharmaFluidType("tranexamic_acid_solution",1000));
    public static final DeferredHolder<FluidType,FluidType> ONDANSETRON_SOLUTION_TYPE=REGISTRY.register("ondansetron_solution",()->new PharmaFluidType("ondansetron_solution",1000));
    public static final DeferredHolder<FluidType,FluidType> PARACETAMOL_SOLUTION_TYPE=REGISTRY.register("paracetamol_solution",()->new PharmaFluidType("paracetamol_solution",1000));

    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_TYPE = REGISTRY.register("hydrogen", HydrogenFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> CHLORINE_TYPE = REGISTRY.register("chlorine", ChlorineFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> SODIUM_TYPE = REGISTRY.register("sodium", SodiumFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> SALT_WATER_TYPE = REGISTRY.register("salt_water", SaltWaterFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> BRINE_TYPE = REGISTRY.register("brine", BrineFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> BLEACH_TYPE = REGISTRY.register("bleach", BleachFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> APPLE_JUICE_TYPE = REGISTRY.register("apple_juice", AppleJuiceFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> VINEGAR_TYPE = REGISTRY.register("vinegar", VinegarFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> AMYGDALIN_TYPE = REGISTRY.register("amygdalin", AmygdalinFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> METHANOL_TYPE = REGISTRY.register("methanol", MethanolFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> WOOD_ALCOHOL_TYPE = REGISTRY.register("wood_alcohol", WoodAlcoholFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> URINE_TYPE = REGISTRY.register("urine", UrineFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> AMMONIA_TYPE = REGISTRY.register("ammonia", AmmoniaFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> COMBUSTION_GEL_TYPE = REGISTRY.register("combustion_gel", CombustionGelFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> AMMONIUM_NITRATE_TYPE = REGISTRY.register("ammonium_nitrate", AmmoniumNitrateFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> METHYLAMINE_TYPE = REGISTRY.register("methylamine", MethylamineFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> HYDROCHLORIC_ACID_TYPE = REGISTRY.register("hydrochloric_acid", HydrochloricAcidFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> PSEUDOEPHEDRINE_TYPE = REGISTRY.register("pseudoephedrine", PseudoephedrineFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> SULFUR_DIOXIDE_TYPE = REGISTRY.register("sulfur_dioxide", SulfurDioxideFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_SULFITE_TYPE = REGISTRY.register("hydrogen_sulfite", HydrogenSulfiteFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> THIODIGLYCOL_TYPE = REGISTRY.register("thiodiglycol", ThiodiglycolFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> SODIUM_ACETATE_TYPE = REGISTRY.register("sodium_acetate", SodiumAcetateFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> NEUTRALIZED_ACID_TYPE = REGISTRY.register("neutralized_acid", NeutralizedAcidFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> NITRIC_ACID_TYPE = REGISTRY.register("nitric_acid", NitricAcidFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> DISTILLED_WATER_TYPE = REGISTRY.register("distilled_water", DistilledWaterFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> SODIUM_HYDROXIDE_TYPE = REGISTRY.register("sodium_hydroxide", SodiumHydroxideFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> SOAP_TYPE = REGISTRY.register("soap", SoapFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> OLEIC_ACID_TYPE = REGISTRY.register("oleic_acid", OleicAcidFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> GLYCEROL_TYPE = REGISTRY.register("glycerol", GlycerolFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> ACETIC_ACID_TYPE = REGISTRY.register("acetic_acid", AceticAcidFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> ACETONE_TYPE = REGISTRY.register("acetone", AcetoneFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> FORMALDEHYDE_TYPE = REGISTRY.register("formaldehyde", FormaldehydeFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_PEROXIDE_TYPE = REGISTRY.register("hydrogen_peroxide", HydrogenPeroxideFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> ACETONE_PEROXIDE_TYPE = REGISTRY.register("acetone_peroxide", AcetonePeroxideFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> NITROGEN_TYPE = REGISTRY.register("nitrogen", NitrogenFluidType::new);
    public static final DeferredHolder<FluidType, FluidType> CHLORINE_CYANIDE_TYPE = REGISTRY.register("chlorine_cyanide", ChlorineCyanideFluidType::new);

    // Боевые отравляющие вещества. Хлор и хлорциан уже заведены выше, у них отдельные
    // типы; оставшимся четырём хватает одного параметризованного класса.
    public static final DeferredHolder<FluidType, FluidType> CARBON_MONOXIDE_TYPE = REGISTRY.register("carbon_monoxide", () -> new CbcGcAgentFluidType("carbon_monoxide", -1000));
    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_CYANIDE_TYPE = REGISTRY.register("hydrogen_cyanide", () -> new CbcGcAgentFluidType("hydrogen_cyanide", -1000));
    public static final DeferredHolder<FluidType, FluidType> PHOSGENE_TYPE = REGISTRY.register("phosgene", () -> new CbcGcAgentFluidType("phosgene", -1000));
    public static final DeferredHolder<FluidType, FluidType> MUSTARD_GAS_TYPE = REGISTRY.register("mustard_gas", () -> new CbcGcAgentFluidType("mustard_gas", -1000));
    public static final DeferredHolder<FluidType, FluidType> CHLOROFORM_TYPE = REGISTRY.register("chloroform", () -> new CbcGcAgentFluidType("chloroform", 1400));
    public static final DeferredHolder<FluidType, FluidType> AMMONIUM_ACETATE_TYPE = REGISTRY.register("ammonium_acetate", () -> new CbcGcAgentFluidType("ammonium_acetate", 1000));
    public static final DeferredHolder<FluidType, FluidType> OXYGEN_TYPE = REGISTRY.register("oxygen", () -> new CbcGcAgentFluidType("oxygen", -1000));
    public static final DeferredHolder<FluidType, FluidType> NAPALM_TYPE = REGISTRY.register("napalm", () -> new CbcGcBurningFluidType("napalm", 900));
    public static final DeferredHolder<FluidType, FluidType> CRYSTAL_BLUE_TYPE = REGISTRY.register("crystal_blue", () -> new CbcGcAgentFluidType("crystal_blue", 1000));
    public static final DeferredHolder<FluidType, FluidType> SULFURIC_ACID_TYPE = REGISTRY.register("sulfuric_acid", () -> new CbcGcAgentFluidType("sulfuric_acid", 1800));
    public static final DeferredHolder<FluidType, FluidType> METHANE_TYPE = REGISTRY.register("methane", () -> new CbcGcAgentFluidType("methane", -1000));
    public static final DeferredHolder<FluidType, FluidType> DETERGENT_TYPE = REGISTRY.register("detergent", () -> new CbcGcAgentFluidType("detergent", 1000));
    public static final DeferredHolder<FluidType, FluidType> NITROGLYCERIN_TYPE = REGISTRY.register("nitroglycerin", () -> new CbcGcAgentFluidType("nitroglycerin", 1600));
    public static final DeferredHolder<FluidType, FluidType> PERACETIC_ACID_TYPE = REGISTRY.register("peracetic_acid", () -> new CbcGcAgentFluidType("peracetic_acid", 1000));
}
