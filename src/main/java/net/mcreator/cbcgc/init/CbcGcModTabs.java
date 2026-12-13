package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;


public class CbcGcModTabs {
    // Keep old saved stacks readable, but don't let vanilla enumerate our legacy bottles.
    public static void hideLegacyPotions(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        var visibility=CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        event.getSearchEntries().stream().filter(stack->stack.getItem() instanceof PotionItem)
                .filter(stack->stack.getOrDefault(DataComponents.POTION_CONTENTS,net.minecraft.world.item.alchemy.PotionContents.EMPTY)
                        .potion().flatMap(holder->holder.unwrapKey())
                        .map(key->key.location().getNamespace().equals(CbcGcMod.MODID)).orElse(false))
                .toList().forEach(stack->event.remove(stack,visibility));
    }
    public static final DeferredRegister<CreativeModeTab> REGISTRY = 
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CbcGcMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CBC_GENEVA_CONVENTION_TAB = REGISTRY.register("cbc_geneva_convention_tab", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("item_group.cbc_gc.cbc_geneva_convention_tab"))
            .icon(() -> {
                var icon=new ItemStack(CbcGcModItems.LAB_JOURNAL.get());
                icon.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(1));
                return icon;
            })
            .displayItems((parameters, output) -> {
                // 1. Блоки мода
                output.accept(CbcGcModItems.ALUMINUM_CASING.get());
                output.accept(CbcGcModItems.FILTER_BASIN.get());
                output.accept(CbcGcModItems.AUTOCLAVE.get());
                output.accept(CbcGcModItems.PHARMA_REACTOR.get());
                output.accept(CbcGcModItems.TABLET_PRESS.get());
                output.accept(CbcGcModItems.PHARMA_PACKER.get());
                output.accept(CbcGcModItems.MEDICAL_COUCH.get());
                output.accept(CbcGcModItems.IV_DRIP.get());
                output.accept(CbcGcModItems.SALINE_BAG.get());
                output.accept(CbcGcModItems.STERILE_DRESSING.get());
                output.accept(CbcGcModItems.STERILE_VESSEL.get());
                output.accept(CbcGcModItems.TABLET_BLEND.get());
                CbcGcModItems.PHARMACY.values().forEach(item->output.accept(item.get()));
                output.accept(CbcGcModItems.RESPIRATORY_KIT.get());
                output.accept(CbcGcModItems.CARDIAC_KIT.get());
                output.accept(CbcGcModItems.FILTERED_WATER_BUCKET.get());
                output.accept(CbcGcModItems.STARCH_PASTE_BUCKET.get());
                output.accept(CbcGcModItems.COATING_SOLUTION_BUCKET.get());
                output.accept(CbcGcModItems.TRANEXAMIC_ACID_SOLUTION_BUCKET.get());
                output.accept(CbcGcModItems.ONDANSETRON_SOLUTION_BUCKET.get());
                output.accept(CbcGcModItems.PARACETAMOL_SOLUTION_BUCKET.get());
                output.accept(CbcGcModItems.FILTERED_WATER_BOTTLE.get());
                output.accept(CbcGcModItems.FILTERED_BOTANICAL_BASE.get());
                output.accept(CbcGcModItems.SPENT_LABORATORY_FILTER.get());
                output.accept(CbcGcModItems.ROCK_SALT_ORE.get());
                output.accept(CbcGcModItems.DEEPSLATE_ROCK_SALT_ORE.get());
                CbcGcFoundationMaterials.ITEM_ENTRIES.values().forEach(item->output.accept(item.get()));
                output.accept(CbcGcModItems.UV_LAMP.get());
                output.accept(CbcGcModBlocks.DUST.get());
                output.accept(CbcGcModBlocks.BAUXITE_ORE.get());
                output.accept(CbcGcModBlocks.DEEPSLATE_BAUXITE_ORE.get());
                output.accept(CbcGcModBlocks.ALUMINUM_BLOCK.get());
                output.accept(CbcGcModBlocks.ALUMINUM_BASIN.get());
                output.accept(CbcGcModBlocks.ALUMINUM_MIXER.get());
                output.accept(CbcGcModBlocks.BIO_WORKBENCH.get());
                output.accept(CbcGcModItems.BLOOD_ANALYZER.get());
                output.accept(CbcGcModItems.MEDICAL_ANALYZER.get());
                output.accept(CbcGcModItems.REFERENCE_STATION.get());
                output.accept(CbcGcModItems.IMMUNE_STATION.get());
                output.accept(CbcGcModItems.MOLECULAR_ANALYZER.get());
                output.accept(CbcGcModItems.SAFE_REFERENCE.get());
                output.accept(CbcGcModItems.MEDICAL_CARD.get());
                output.accept(CbcGcModItems.LAB_JOURNAL.get());
                output.accept(CbcGcModItems.EMPTY_THERMOMETER.get());
                output.accept(CbcGcModItems.THERMOMETER.get());
                output.accept(CbcGcModItems.RAPID_TEST.get());
                output.accept(CbcGcModItems.STETHOSCOPE.get());
                output.accept(CbcGcModItems.REFLEX_HAMMER.get());
                output.accept(CbcGcModItems.THERMOMETER_SHARDS.get());
                output.accept(CbcGcModItems.GENOME_DSDNA.get());
                output.accept(CbcGcModItems.GENOME_SSDNA.get());
                output.accept(CbcGcModItems.GENOME_DSRNA.get());
                output.accept(CbcGcModItems.GENOME_SSRNA_PLUS.get());
                output.accept(CbcGcModItems.GENOME_SSRNA_MINUS.get());
                output.accept(CbcGcModItems.GENOME_SSRNA_RT.get());
                output.accept(CbcGcModItems.CAPSID_ICOSAHEDRAL.get());
                output.accept(CbcGcModItems.CAPSID_HELICAL.get());
                output.accept(CbcGcModItems.CAPSID_BULLET.get());
                output.accept(CbcGcModItems.CAPSID_BRICK.get());
                output.accept(CbcGcModItems.CAPSID_CONICAL.get());
                output.accept(CbcGcModItems.CAPSID_PLEOMORPHIC.get());
                output.accept(CbcGcModItems.ENVELOPE_NAKED.get());
                output.accept(CbcGcModItems.ENVELOPE_LIPID.get());
                output.accept(CbcGcModItems.ENVELOPE_DOUBLE_LAYER.get());
                output.accept(CbcGcModItems.ENVELOPE_PSEUDO.get());
                output.accept(CbcGcModItems.SURFACE_CLASSIC.get());
                output.accept(CbcGcModItems.SURFACE_ENZYMATIC.get());
                output.accept(CbcGcModItems.SURFACE_DOUBLE_LOCK.get());
                output.accept(CbcGcModItems.SURFACE_GLYCAN.get());
                output.accept(CbcGcModItems.PATHOGEN_SAMPLE.get());
                output.accept(CbcGcModItems.BASIC_AMINO_ACID_KIT.get());
                output.accept(CbcGcModItems.ORGANIC_CONCENTRATE.get());
                output.accept(CbcGcModItems.PURIFIED_AMINO_ACID_KIT.get());
                output.accept(CbcGcModItems.PRECISION_AMINO_ACID_KIT.get());
                output.accept(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get());
                output.accept(CbcGcModItems.PURIFIED_NUCLEOTIDE_KIT.get());
                output.accept(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get());
                for (var module : net.mcreator.cbcgc.bio.CbcGcPathogenModules.MVP) {
                    output.accept(net.mcreator.cbcgc.item.CbcGcModuleItem.create(new net.mcreator.cbcgc.bio.CbcGcModuleData(
                            module.id(),1,net.minecraft.resources.ResourceLocation.withDefaultNamespace("cow"),false,1)));
                }
                output.accept(CbcGcModItems.TEST_TUBE.get());
                output.accept(CbcGcModItems.SYRINGE.get());
                output.accept(CbcGcModItems.MEDICAL_MASK.get());
                output.accept(CbcGcModItems.FILTER_BIOLOGICAL.get());
                output.accept(CbcGcModItems.EQUIPMENT_ANTISEPTIC.get());
                output.accept(CbcGcModItems.SYMPTOM_DEBUG.get());
                output.accept(CbcGcModItems.TRANSMISSION_DEBUG.get());
                output.accept(CbcGcModItems.PROGRESSION_DEBUG.get());
                output.accept(CbcGcModItems.EMERGENCY_STABILIZER.get());
                output.accept(CbcGcModItems.FLAMETHROWER.get());
                output.accept(CbcGcModItems.FLAME_STAND.get());

                // 2. Предметы и ведра мода
                output.accept(CbcGcModItems.ALUMINUM_HOSE.get());
                output.accept(CbcGcModItems.SULFUR_CRYSTAL.get());
                output.accept(CbcGcModItems.SILICON_CRYSTAL.get());
                output.accept(CbcGcModItems.RAW_BAUXITE.get());
                output.accept(CbcGcModItems.ALUMINUM_INGOT.get());
                output.accept(CbcGcModItems.ALUMISILICATE_INGOT.get());
                output.accept(CbcGcModItems.ALUMISULFATE_INGOT.get());
                output.accept(CbcGcModItems.SALT.get());
                output.accept(CbcGcModItems.CYANIDE_DUST.get());
                output.accept(CbcGcModItems.PHOSPHORUS_DUST.get());
                output.accept(CbcGcModItems.NITRATE_DUST.get());
                output.accept(CbcGcModItems.NITRITE_DUST.get());
                output.accept(CbcGcModItems.QUICKLIME_DUST.get());
                output.accept(CbcGcModItems.CALCIUM_ACETATE.get());
                output.accept(CbcGcModItems.AMMONIUM_CHLORIDE.get());
                output.accept(CbcGcModItems.AMMONIUM_NITRITE_DUST.get());
                output.accept(CbcGcModItems.SULFUR_DUST.get());
                output.accept(CbcGcModItems.BAUXITE_DUST.get());
                output.accept(CbcGcModItems.ALUMINUM_DUST.get());
                output.accept(CbcGcModItems.WASHED_BAUXITE.get());
                output.accept(CbcGcModItems.ALUMINA.get());
                output.accept(CbcGcModItems.ALUMINUM_PLATE.get());
                output.accept(CbcGcModItems.ROCK_SALT.get());
                output.accept(CbcGcModItems.PURIFIED_SALT.get());
                output.accept(CbcGcModItems.STARCH.get());
                output.accept(CbcGcModItems.CELLULOSE.get());
                output.accept(CbcGcModItems.GLUCOSE.get());

                // 2a. Сменные фильтры противогаза
                output.accept(CbcGcModItems.FILTER_BLOOD.get());
                output.accept(CbcGcModItems.FILTER_ACID.get());
                output.accept(CbcGcModItems.FILTER_ORGANIC.get());
                output.accept(CbcGcModItems.FILTER_SIMPLE.get());
                output.accept(CbcGcModItems.FILTER_UNIVERSAL.get());
                output.accept(CbcGcModItems.GAS_ANALYZER.get());
                output.accept(CbcGcModItems.HAZMAT_SUIT.get());
                output.accept(CbcGcModItems.HAZMAT_LEGGINGS.get());
                output.accept(CbcGcModItems.HAZMAT_BOOTS.get());

                // 2b. S.E.V.A.: сплав, сет, баллон
                output.accept(CbcGcModItems.SEVA_ALLOY.get());
                output.accept(CbcGcModItems.SEVA_HELMET.get());
                output.accept(CbcGcModItems.SEVA_SUIT.get());
                output.accept(CbcGcModItems.SEVA_LEGGINGS.get());
                output.accept(CbcGcModItems.SEVA_BOOTS.get());
                output.accept(CbcGcModItems.SEVA_TANK.get());

                // 2c. Цепочка композитной бронепластины
                output.accept(CbcGcModItems.SEVA_SEMI_PRODUCT.get());
                output.accept(CbcGcModItems.SEVA_FRAMEWORK.get());
                output.accept(CbcGcModItems.SEVA_PREFORM.get());
                output.accept(CbcGcModItems.SEVA_QUENCHED_BASE.get());
                output.accept(CbcGcModItems.SEVA_COMPOSITE_PLATE.get());
                output.accept(CbcGcModItems.SEVA_COMPOSITE_PLATE_PASSIVATED.get());
                output.accept(CbcGcModItems.SEVA_BOLT.get());

                output.accept(CbcGcModItems.HYDROGEN_BUCKET.get());
                output.accept(CbcGcModItems.CHLORINE_BUCKET.get());
                output.accept(CbcGcModItems.SODIUM_BUCKET.get());
                output.accept(CbcGcModItems.SALT_WATER_BUCKET.get());
                output.accept(CbcGcModItems.BRINE_BUCKET.get());
                output.accept(CbcGcModItems.BLEACH_BUCKET.get());
                output.accept(CbcGcModItems.APPLE_JUICE_BUCKET.get());
                output.accept(CbcGcModItems.VINEGAR_BUCKET.get());
                output.accept(CbcGcModItems.AMYGDALIN_BUCKET.get());
                output.accept(CbcGcModItems.METHANOL_BUCKET.get());
                output.accept(CbcGcModItems.WOOD_ALCOHOL_BUCKET.get());
                output.accept(CbcGcModItems.URINE_BUCKET.get());
                output.accept(CbcGcModItems.AMMONIA_BUCKET.get());
                output.accept(CbcGcModItems.COMBUSTION_GEL_BUCKET.get());
                output.accept(CbcGcModItems.AMMONIUM_NITRATE_BUCKET.get());
                output.accept(CbcGcModItems.METHYLAMINE_BUCKET.get());
                output.accept(CbcGcModItems.HYDROCHLORIC_ACID_BUCKET.get());
                output.accept(CbcGcModItems.PSEUDOEPHEDRINE_BUCKET.get());
                output.accept(CbcGcModItems.SULFUR_DIOXIDE_BUCKET.get());
                output.accept(CbcGcModItems.HYDROGEN_SULFITE_BUCKET.get());
                output.accept(CbcGcModItems.THIODIGLYCOL_BUCKET.get());
                output.accept(CbcGcModItems.SODIUM_ACETATE_BUCKET.get());
                output.accept(CbcGcModItems.NEUTRALIZED_ACID_BUCKET.get());
                output.accept(CbcGcModItems.NITRIC_ACID_BUCKET.get());
                output.accept(CbcGcModItems.DISTILLED_WATER_BUCKET.get());
                output.accept(CbcGcModItems.SODIUM_HYDROXIDE_BUCKET.get());
                output.accept(CbcGcModItems.SOAP_BUCKET.get());
                output.accept(CbcGcModItems.OLEIC_ACID_BUCKET.get());
                output.accept(CbcGcModItems.GLYCEROL_BUCKET.get());
                output.accept(CbcGcModItems.ACETIC_ACID_BUCKET.get());
                output.accept(CbcGcModItems.ACETONE_BUCKET.get());
                output.accept(CbcGcModItems.FORMALDEHYDE_BUCKET.get());
                output.accept(CbcGcModItems.HYDROGEN_PEROXIDE_BUCKET.get());
                output.accept(CbcGcModItems.ACETONE_PEROXIDE_BUCKET.get());
                output.accept(CbcGcModItems.NITROGEN_BUCKET.get());
                output.accept(CbcGcModItems.CHLORINE_CYANIDE_BUCKET.get());
                output.accept(CbcGcModItems.CARBON_MONOXIDE_BUCKET.get());
                output.accept(CbcGcModItems.HYDROGEN_CYANIDE_BUCKET.get());
                output.accept(CbcGcModItems.PHOSGENE_BUCKET.get());
                output.accept(CbcGcModItems.MUSTARD_GAS_BUCKET.get());
                output.accept(CbcGcModItems.CHLOROFORM_BUCKET.get());
                output.accept(CbcGcModItems.AMMONIUM_ACETATE_BUCKET.get());
                output.accept(CbcGcModItems.OXYGEN_BUCKET.get());
                output.accept(CbcGcModItems.NAPALM_BUCKET.get());
                output.accept(CbcGcModItems.CRYSTAL_BLUE_BUCKET.get());
                output.accept(CbcGcModItems.SULFURIC_ACID_BUCKET.get());
                output.accept(CbcGcModItems.METHANE_BUCKET.get());
                output.accept(CbcGcModItems.DETERGENT_BUCKET.get());
                output.accept(CbcGcModItems.NITROGLYCERIN_BUCKET.get());
                output.accept(CbcGcModItems.PERACETIC_ACID_BUCKET.get());

            })
            .build()
    );
}
