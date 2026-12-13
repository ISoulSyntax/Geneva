package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.fluid.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CbcGcModFluids {
    public static final DeferredRegister<Fluid> REGISTRY = DeferredRegister.create(Registries.FLUID, "cbc_gc");
    public static final DeferredHolder<Fluid,FlowingFluid> FILTERED_WATER=REGISTRY.register("filtered_water",FilteredWaterFluid.Source::new);
    public static final DeferredHolder<Fluid,FlowingFluid> FLOWING_FILTERED_WATER=REGISTRY.register("flowing_filtered_water",FilteredWaterFluid.Flowing::new);
    public static final DeferredHolder<Fluid,FlowingFluid> STARCH_PASTE=REGISTRY.register("starch_paste",()->new BaseFlowingFluid.Source(starchPaste()));
    public static final DeferredHolder<Fluid,FlowingFluid> FLOWING_STARCH_PASTE=REGISTRY.register("flowing_starch_paste",()->new BaseFlowingFluid.Flowing(starchPaste()));
    public static final DeferredHolder<Fluid,FlowingFluid> COATING_SOLUTION=REGISTRY.register("coating_solution",()->new BaseFlowingFluid.Source(coatingSolution()));
    public static final DeferredHolder<Fluid,FlowingFluid> FLOWING_COATING_SOLUTION=REGISTRY.register("flowing_coating_solution",()->new BaseFlowingFluid.Flowing(coatingSolution()));
    public static final DeferredHolder<Fluid,FlowingFluid> TRANEXAMIC_ACID_SOLUTION=REGISTRY.register("tranexamic_acid_solution",()->new BaseFlowingFluid.Source(tranexamic()));
    public static final DeferredHolder<Fluid,FlowingFluid> FLOWING_TRANEXAMIC_ACID_SOLUTION=REGISTRY.register("flowing_tranexamic_acid_solution",()->new BaseFlowingFluid.Flowing(tranexamic()));
    public static final DeferredHolder<Fluid,FlowingFluid> ONDANSETRON_SOLUTION=REGISTRY.register("ondansetron_solution",()->new BaseFlowingFluid.Source(ondansetron()));
    public static final DeferredHolder<Fluid,FlowingFluid> FLOWING_ONDANSETRON_SOLUTION=REGISTRY.register("flowing_ondansetron_solution",()->new BaseFlowingFluid.Flowing(ondansetron()));
    public static final DeferredHolder<Fluid,FlowingFluid> PARACETAMOL_SOLUTION=REGISTRY.register("paracetamol_solution",()->new BaseFlowingFluid.Source(paracetamol()));
    public static final DeferredHolder<Fluid,FlowingFluid> FLOWING_PARACETAMOL_SOLUTION=REGISTRY.register("flowing_paracetamol_solution",()->new BaseFlowingFluid.Flowing(paracetamol()));

    private static BaseFlowingFluid.Properties tranexamic() {
        return new BaseFlowingFluid.Properties(CbcGcModFluidTypes.TRANEXAMIC_ACID_SOLUTION_TYPE,TRANEXAMIC_ACID_SOLUTION,FLOWING_TRANEXAMIC_ACID_SOLUTION)
                .bucket(CbcGcModItems.TRANEXAMIC_ACID_SOLUTION_BUCKET).block(()->(net.minecraft.world.level.block.LiquidBlock)CbcGcModBlocks.TRANEXAMIC_ACID_SOLUTION.get())
                .tickRate(5).explosionResistance(100F);
    }
    private static BaseFlowingFluid.Properties ondansetron() {
        return new BaseFlowingFluid.Properties(CbcGcModFluidTypes.ONDANSETRON_SOLUTION_TYPE,ONDANSETRON_SOLUTION,FLOWING_ONDANSETRON_SOLUTION)
                .bucket(CbcGcModItems.ONDANSETRON_SOLUTION_BUCKET).block(()->(net.minecraft.world.level.block.LiquidBlock)CbcGcModBlocks.ONDANSETRON_SOLUTION.get())
                .tickRate(5).explosionResistance(100F);
    }
    private static BaseFlowingFluid.Properties paracetamol() {
        return new BaseFlowingFluid.Properties(CbcGcModFluidTypes.PARACETAMOL_SOLUTION_TYPE,PARACETAMOL_SOLUTION,FLOWING_PARACETAMOL_SOLUTION)
                .bucket(CbcGcModItems.PARACETAMOL_SOLUTION_BUCKET).block(()->(net.minecraft.world.level.block.LiquidBlock)CbcGcModBlocks.PARACETAMOL_SOLUTION.get())
                .tickRate(5).explosionResistance(100F);
    }

    private static BaseFlowingFluid.Properties starchPaste() {
        return new BaseFlowingFluid.Properties(CbcGcModFluidTypes.STARCH_PASTE_TYPE,STARCH_PASTE,FLOWING_STARCH_PASTE)
                .bucket(CbcGcModItems.STARCH_PASTE_BUCKET).block(()->(net.minecraft.world.level.block.LiquidBlock)CbcGcModBlocks.STARCH_PASTE.get())
                .tickRate(15).levelDecreasePerBlock(2).explosionResistance(100F);
    }
    private static BaseFlowingFluid.Properties coatingSolution() {
        return new BaseFlowingFluid.Properties(CbcGcModFluidTypes.COATING_SOLUTION_TYPE,COATING_SOLUTION,FLOWING_COATING_SOLUTION)
                .bucket(CbcGcModItems.COATING_SOLUTION_BUCKET).block(()->(net.minecraft.world.level.block.LiquidBlock)CbcGcModBlocks.COATING_SOLUTION.get())
                .tickRate(7).explosionResistance(100F);
    }

    public static final DeferredHolder<Fluid, FlowingFluid> HYDROGEN = REGISTRY.register("hydrogen", HydrogenFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_HYDROGEN = REGISTRY.register("flowing_hydrogen", HydrogenFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> CHLORINE = REGISTRY.register("chlorine", ChlorineFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_CHLORINE = REGISTRY.register("flowing_chlorine", ChlorineFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SODIUM = REGISTRY.register("sodium", SodiumFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SODIUM = REGISTRY.register("flowing_sodium", SodiumFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SALT_WATER = REGISTRY.register("salt_water", SaltWaterFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SALT_WATER = REGISTRY.register("flowing_salt_water", SaltWaterFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> BRINE = REGISTRY.register("brine", BrineFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_BRINE = REGISTRY.register("flowing_brine", BrineFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> BLEACH = REGISTRY.register("bleach", BleachFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_BLEACH = REGISTRY.register("flowing_bleach", BleachFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> APPLE_JUICE = REGISTRY.register("apple_juice", AppleJuiceFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_APPLE_JUICE = REGISTRY.register("flowing_apple_juice", AppleJuiceFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> VINEGAR = REGISTRY.register("vinegar", VinegarFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_VINEGAR = REGISTRY.register("flowing_vinegar", VinegarFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> AMYGDALIN = REGISTRY.register("amygdalin", AmygdalinFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_AMYGDALIN = REGISTRY.register("flowing_amygdalin", AmygdalinFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> METHANOL = REGISTRY.register("methanol", MethanolFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_METHANOL = REGISTRY.register("flowing_methanol", MethanolFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> WOOD_ALCOHOL = REGISTRY.register("wood_alcohol", WoodAlcoholFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_WOOD_ALCOHOL = REGISTRY.register("flowing_wood_alcohol", WoodAlcoholFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> URINE = REGISTRY.register("urine", UrineFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_URINE = REGISTRY.register("flowing_urine", UrineFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> AMMONIA = REGISTRY.register("ammonia", AmmoniaFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_AMMONIA = REGISTRY.register("flowing_ammonia", AmmoniaFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> COMBUSTION_GEL = REGISTRY.register("combustion_gel", CombustionGelFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_COMBUSTION_GEL = REGISTRY.register("flowing_combustion_gel", CombustionGelFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> AMMONIUM_NITRATE = REGISTRY.register("ammonium_nitrate", AmmoniumNitrateFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_AMMONIUM_NITRATE = REGISTRY.register("flowing_ammonium_nitrate", AmmoniumNitrateFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> METHYLAMINE = REGISTRY.register("methylamine", MethylamineFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_METHYLAMINE = REGISTRY.register("flowing_methylamine", MethylamineFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> HYDROCHLORIC_ACID = REGISTRY.register("hydrochloric_acid", HydrochloricAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_HYDROCHLORIC_ACID = REGISTRY.register("flowing_hydrochloric_acid", HydrochloricAcidFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> PSEUDOEPHEDRINE = REGISTRY.register("pseudoephedrine", PseudoephedrineFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_PSEUDOEPHEDRINE = REGISTRY.register("flowing_pseudoephedrine", PseudoephedrineFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SULFUR_DIOXIDE = REGISTRY.register("sulfur_dioxide", SulfurDioxideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SULFUR_DIOXIDE = REGISTRY.register("flowing_sulfur_dioxide", SulfurDioxideFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> HYDROGEN_SULFITE = REGISTRY.register("hydrogen_sulfite", HydrogenSulfiteFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_HYDROGEN_SULFITE = REGISTRY.register("flowing_hydrogen_sulfite", HydrogenSulfiteFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> THIODIGLYCOL = REGISTRY.register("thiodiglycol", ThiodiglycolFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_THIODIGLYCOL = REGISTRY.register("flowing_thiodiglycol", ThiodiglycolFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SODIUM_ACETATE = REGISTRY.register("sodium_acetate", SodiumAcetateFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SODIUM_ACETATE = REGISTRY.register("flowing_sodium_acetate", SodiumAcetateFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> NEUTRALIZED_ACID = REGISTRY.register("neutralized_acid", NeutralizedAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_NEUTRALIZED_ACID = REGISTRY.register("flowing_neutralized_acid", NeutralizedAcidFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> NITRIC_ACID = REGISTRY.register("nitric_acid", NitricAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_NITRIC_ACID = REGISTRY.register("flowing_nitric_acid", NitricAcidFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> DISTILLED_WATER = REGISTRY.register("distilled_water", DistilledWaterFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_DISTILLED_WATER = REGISTRY.register("flowing_distilled_water", DistilledWaterFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SODIUM_HYDROXIDE = REGISTRY.register("sodium_hydroxide", SodiumHydroxideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SODIUM_HYDROXIDE = REGISTRY.register("flowing_sodium_hydroxide", SodiumHydroxideFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> SOAP = REGISTRY.register("soap", SoapFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SOAP = REGISTRY.register("flowing_soap", SoapFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> OLEIC_ACID = REGISTRY.register("oleic_acid", OleicAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_OLEIC_ACID = REGISTRY.register("flowing_oleic_acid", OleicAcidFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> GLYCEROL = REGISTRY.register("glycerol", GlycerolFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_GLYCEROL = REGISTRY.register("flowing_glycerol", GlycerolFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> ACETIC_ACID = REGISTRY.register("acetic_acid", AceticAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_ACETIC_ACID = REGISTRY.register("flowing_acetic_acid", AceticAcidFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> ACETONE = REGISTRY.register("acetone", AcetoneFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_ACETONE = REGISTRY.register("flowing_acetone", AcetoneFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> FORMALDEHYDE = REGISTRY.register("formaldehyde", FormaldehydeFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_FORMALDEHYDE = REGISTRY.register("flowing_formaldehyde", FormaldehydeFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> HYDROGEN_PEROXIDE = REGISTRY.register("hydrogen_peroxide", HydrogenPeroxideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_HYDROGEN_PEROXIDE = REGISTRY.register("flowing_hydrogen_peroxide", HydrogenPeroxideFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> ACETONE_PEROXIDE = REGISTRY.register("acetone_peroxide", AcetonePeroxideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_ACETONE_PEROXIDE = REGISTRY.register("flowing_acetone_peroxide", AcetonePeroxideFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> NITROGEN = REGISTRY.register("nitrogen", NitrogenFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_NITROGEN = REGISTRY.register("flowing_nitrogen", NitrogenFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> CHLORINE_CYANIDE = REGISTRY.register("chlorine_cyanide", ChlorineCyanideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_CHLORINE_CYANIDE = REGISTRY.register("flowing_chlorine_cyanide", ChlorineCyanideFluid.Flowing::new);

    // Боевые отравляющие вещества. Кроме хлора и хлорциана выше, их ещё нужно уметь
    // выливать из ведра и отравлять окунувшегося — см. CbcGcCwaFluids.
    public static final DeferredHolder<Fluid, FlowingFluid> CARBON_MONOXIDE = REGISTRY.register("carbon_monoxide", CarbonMonoxideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_CARBON_MONOXIDE = REGISTRY.register("flowing_carbon_monoxide", CarbonMonoxideFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> HYDROGEN_CYANIDE = REGISTRY.register("hydrogen_cyanide", HydrogenCyanideFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_HYDROGEN_CYANIDE = REGISTRY.register("flowing_hydrogen_cyanide", HydrogenCyanideFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> PHOSGENE = REGISTRY.register("phosgene", PhosgeneFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_PHOSGENE = REGISTRY.register("flowing_phosgene", PhosgeneFluid.Flowing::new);

    public static final DeferredHolder<Fluid, FlowingFluid> MUSTARD_GAS = REGISTRY.register("mustard_gas", MustardGasFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_MUSTARD_GAS = REGISTRY.register("flowing_mustard_gas", MustardGasFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> CHLOROFORM = REGISTRY.register("chloroform", ChloroformFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_CHLOROFORM = REGISTRY.register("flowing_chloroform", ChloroformFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> AMMONIUM_ACETATE = REGISTRY.register("ammonium_acetate", AmmoniumAcetateFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_AMMONIUM_ACETATE = REGISTRY.register("flowing_ammonium_acetate", AmmoniumAcetateFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> OXYGEN = REGISTRY.register("oxygen", OxygenFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_OXYGEN = REGISTRY.register("flowing_oxygen", OxygenFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> NAPALM = REGISTRY.register("napalm", NapalmFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_NAPALM = REGISTRY.register("flowing_napalm", NapalmFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> CRYSTAL_BLUE = REGISTRY.register("crystal_blue", CrystalBlueFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_CRYSTAL_BLUE = REGISTRY.register("flowing_crystal_blue", CrystalBlueFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> SULFURIC_ACID = REGISTRY.register("sulfuric_acid", SulfuricAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_SULFURIC_ACID = REGISTRY.register("flowing_sulfuric_acid", SulfuricAcidFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> METHANE = REGISTRY.register("methane", MethaneFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_METHANE = REGISTRY.register("flowing_methane", MethaneFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> DETERGENT = REGISTRY.register("detergent", DetergentFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_DETERGENT = REGISTRY.register("flowing_detergent", DetergentFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> NITROGLYCERIN = REGISTRY.register("nitroglycerin", NitroglycerinFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_NITROGLYCERIN = REGISTRY.register("flowing_nitroglycerin", NitroglycerinFluid.Flowing::new);
    public static final DeferredHolder<Fluid, FlowingFluid> PERACETIC_ACID = REGISTRY.register("peracetic_acid", PeraceticAcidFluid.Source::new);
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_PERACETIC_ACID = REGISTRY.register("flowing_peracetic_acid", PeraceticAcidFluid.Flowing::new);
}
