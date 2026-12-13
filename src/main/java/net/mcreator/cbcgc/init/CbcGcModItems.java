package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.gasmask.CbcGcFilterGroup;
import net.mcreator.cbcgc.gasmask.CbcGcGasMaskFilters;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.bio.CbcGcTreatment.Aid;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CbcGcModItems {
    public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems("cbc_gc");
    public static final DeferredItem<Item> FILTER_BASIN=block(CbcGcModBlocks.FILTER_BASIN);
    public static final DeferredItem<Item> MEDICAL_COUCH=block(CbcGcModBlocks.MEDICAL_COUCH);
    public static final DeferredItem<Item> IV_DRIP=block(CbcGcModBlocks.IV_DRIP);
    public static final DeferredItem<Item> SALINE_BAG=REGISTRY.registerSimpleItem("saline_bag");
    public static final DeferredItem<Item> AUTOCLAVE=block(CbcGcModBlocks.AUTOCLAVE);
    public static final DeferredItem<Item> PHARMA_REACTOR=block(CbcGcModBlocks.PHARMA_REACTOR);
    public static final DeferredItem<Item> TABLET_PRESS=block(CbcGcModBlocks.TABLET_PRESS);
    public static final DeferredItem<Item> PHARMA_PACKER=block(CbcGcModBlocks.PHARMA_PACKER);
    public static final DeferredItem<Item> STERILE_DRESSING=REGISTRY.registerSimpleItem("sterile_dressing");
    public static final DeferredItem<Item> STERILE_VESSEL=REGISTRY.registerSimpleItem("sterile_vessel");
    public static final DeferredItem<Item> TABLET_BLEND=REGISTRY.registerSimpleItem("tablet_blend");
    public static final DeferredItem<Item> STABILIZER_TABLET=REGISTRY.registerSimpleItem("stabilizer_tablet");
    public static final DeferredItem<Item> FILTERED_WATER_BUCKET=REGISTRY.register("filtered_water_bucket",CbcGcFilteredWaterBucketItem::new);
    private static DeferredItem<Item> pharmaBucket(DeferredHolder<net.minecraft.world.level.material.Fluid,net.minecraft.world.level.material.FlowingFluid> fluid) {
        return REGISTRY.register(fluid.getId().getPath()+"_bucket",()->new net.minecraft.world.item.BucketItem(fluid.get(),
                new Item.Properties().stacksTo(1).craftRemainder(net.minecraft.world.item.Items.BUCKET)));
    }
    public static final DeferredItem<Item> STARCH_PASTE_BUCKET=pharmaBucket(CbcGcModFluids.STARCH_PASTE);
    public static final DeferredItem<Item> COATING_SOLUTION_BUCKET=pharmaBucket(CbcGcModFluids.COATING_SOLUTION);
    public static final DeferredItem<Item> TRANEXAMIC_ACID_SOLUTION_BUCKET=pharmaBucket(CbcGcModFluids.TRANEXAMIC_ACID_SOLUTION);
    public static final DeferredItem<Item> ONDANSETRON_SOLUTION_BUCKET=pharmaBucket(CbcGcModFluids.ONDANSETRON_SOLUTION);
    public static final DeferredItem<Item> PARACETAMOL_SOLUTION_BUCKET=pharmaBucket(CbcGcModFluids.PARACETAMOL_SOLUTION);
    public static final DeferredItem<Item> FILTERED_WATER_BOTTLE=REGISTRY.register("filtered_water_bottle",
            CbcGcFilteredWaterBottleItem::new);
    public static final DeferredItem<Item> FILTERED_BOTANICAL_BASE=REGISTRY.register("filtered_botanical_base",
            ()->new CbcGcFiltrationBaseItem(new Item.Properties()));
    public static final DeferredItem<Item> SPENT_LABORATORY_FILTER=REGISTRY.register("spent_laboratory_filter",
            ()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> ALUMINUM_CASING=block(CbcGcModBlocks.ALUMINUM_CASING);
    public static final DeferredItem<Item> ROCK_SALT_ORE=block(CbcGcModBlocks.ROCK_SALT_ORE);
    public static final DeferredItem<Item> DEEPSLATE_ROCK_SALT_ORE=block(CbcGcModBlocks.DEEPSLATE_ROCK_SALT_ORE);
    public static final DeferredItem<Item> WASHED_BAUXITE=REGISTRY.register("washed_bauxite",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> ALUMINA=REGISTRY.register("alumina",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> ALUMINUM_PLATE=REGISTRY.register("aluminum_plate",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> ROCK_SALT=REGISTRY.register("rock_salt",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> PURIFIED_SALT=REGISTRY.register("purified_salt",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> STARCH=REGISTRY.register("starch",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> CELLULOSE=REGISTRY.register("cellulose",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> GLUCOSE=REGISTRY.register("glucose",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> MOLECULAR_ANALYZER=block(CbcGcModBlocks.MOLECULAR_ANALYZER);
    public static final DeferredItem<Item> REFERENCE_STATION=block(CbcGcModBlocks.REFERENCE_STATION);
    public static final DeferredItem<Item> IMMUNE_STATION=block(CbcGcModBlocks.IMMUNE_STATION);
    public static final DeferredItem<Item> SERUM_AMPOULE=REGISTRY.register("serum_ampoule",CbcGcImmuneAmpouleItem::new);
    public static final DeferredItem<Item> VACCINE_AMPOULE=REGISTRY.register("vaccine_ampoule",CbcGcImmuneAmpouleItem::new);
    public static final DeferredItem<Item> SAFE_REFERENCE=REGISTRY.register("safe_reference",CbcGcSafeReferenceItem::new);
    public static final DeferredItem<Item> UV_LAMP=block(CbcGcModBlocks.UV_LAMP);
    public static final DeferredItem<Item> SYRINGE = REGISTRY.register("syringe",CbcGcSyringeItem::new);
    public static final DeferredItem<Item> MEDICAL_CARD = REGISTRY.register("medical_card",CbcGcMedicalCardItem::new);
    public static final DeferredItem<Item> LAB_JOURNAL = REGISTRY.register("lab_journal",CbcGcLabJournalItem::new);
    public static final DeferredItem<Item> EMPTY_THERMOMETER=REGISTRY.register("empty_thermometer",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> THERMOMETER=REGISTRY.register("thermometer",()->new CbcGcDiagnosticItem(0));
    public static final DeferredItem<Item> STETHOSCOPE=REGISTRY.register("stethoscope",()->new CbcGcDiagnosticItem(1));
    public static final DeferredItem<Item> REFLEX_HAMMER=REGISTRY.register("reflex_hammer",()->new CbcGcDiagnosticItem(2));
    public static final DeferredItem<Item> THERMOMETER_SHARDS=REGISTRY.register("thermometer_shards",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> RAPID_TEST=REGISTRY.register("rapid_test",CbcGcRapidTestItem::new);
    public static final DeferredItem<Item> MEDICAL_MASK=REGISTRY.register("medical_mask",CbcGcMedicalMaskItem::new);
    public static final DeferredItem<Item> EQUIPMENT_ANTISEPTIC=REGISTRY.register("equipment_antiseptic",CbcGcEquipmentAntisepticItem::new);
    public static final DeferredItem<Item> SYMPTOM_DEBUG = REGISTRY.register("symptom_debug",CbcGcSymptomDebugItem::new);
    public static final DeferredItem<Item> TRANSMISSION_DEBUG = REGISTRY.register("transmission_debug",CbcGcTransmissionDebugItem::new);
    public static final DeferredItem<Item> PROGRESSION_DEBUG = REGISTRY.register("progression_debug",CbcGcProgressionDebugItem::new);
    private static DeferredItem<Item> aid(Aid aid) {
        return REGISTRY.register(aid.id,()->new CbcGcTreatmentItem(aid,aid.tablet()));
    }
    public static final DeferredItem<Item> EMERGENCY_STABILIZER=aid(Aid.DRESSING);
    public static final DeferredItem<Item> RESPIRATORY_KIT=aid(Aid.RESPIRATORY);
    public static final DeferredItem<Item> CARDIAC_KIT=aid(Aid.CARDIAC);
    public static final java.util.Map<String,DeferredItem<Item>> PHARMACY=new java.util.LinkedHashMap<>();
    static {
        for(String id:java.util.List.of("blister_stock","salicylate_fraction","acetyl_cartridge","biosynthesis_cassette",
                "heterocyclic_fraction","amino_fraction","empty_oxygen_cartridge","oxygen_cartridge","electrode_pair",
                "aromatic_fraction","aminophenol_fraction","chiral_resin","nucleoside_fraction","pyrimidine_core",
                "pyrazine_core","dry_binder","coated_pellets","glass_ampoule","sterile_ampoule","capsule_shell","empty_iv_bag"))
            PHARMACY.put(id,REGISTRY.registerSimpleItem(id));
        for(var medicine:net.mcreator.cbcgc.bio.CbcGcInjection.values()) {
            String id=medicine.id+"_ampoule";
            PHARMACY.put(id,REGISTRY.register(id,()->new CbcGcAmpouleItem(medicine)));
        }
        for(var drug:Aid.values())if(drug.tablet()) {
            for(String suffix:java.util.List.of("_substance","_granules"))
                PHARMACY.put(drug.id+suffix,REGISTRY.registerSimpleItem(drug.id+suffix));
            PHARMACY.put(drug.id+"_tablet",REGISTRY.register(drug.id+"_tablet",()->new CbcGcTreatmentItem(drug,false)));
            PHARMACY.put(drug.id,aid(drug));
            if(drug==Aid.DEXTROMETHORPHAN || drug==Aid.TRANEXAMIC) {
                String capsule=drug.id+"_capsule";
                PHARMACY.put(capsule,REGISTRY.register(capsule,()->new CbcGcTreatmentItem(drug,false)));
                PHARMACY.put(capsule+"_blister",REGISTRY.register(capsule+"_blister",()->new CbcGcTreatmentItem(drug,true)));
            }
        }
    }
    public static final DeferredItem<Item> FLAME_STAND = block(CbcGcModBlocks.FLAME_STAND);
    public static final DeferredItem<Item> CHARRED_LOG = block(CbcGcModBlocks.CHARRED_LOG);
    public static final DeferredItem<Item> CHARRED_PLANKS = block(CbcGcModBlocks.CHARRED_PLANKS);

    public static final DeferredItem<Item> DUST = block(CbcGcModBlocks.DUST);
    public static final DeferredItem<Item> BAUXITE_ORE = block(CbcGcModBlocks.BAUXITE_ORE);
    public static final DeferredItem<Item> DEEPSLATE_BAUXITE_ORE = block(CbcGcModBlocks.DEEPSLATE_BAUXITE_ORE);
    public static final DeferredItem<Item> ALUMINUM_BLOCK = block(CbcGcModBlocks.ALUMINUM_BLOCK);
    public static final DeferredItem<Item> ALUMINUM_BASIN = block(CbcGcModBlocks.ALUMINUM_BASIN);
    public static final DeferredItem<Item> ALUMINUM_MIXER = block(CbcGcModBlocks.ALUMINUM_MIXER);
    public static final DeferredItem<Item> BIO_WORKBENCH = block(CbcGcModBlocks.BIO_WORKBENCH);
    public static final DeferredItem<Item> BLOOD_ANALYZER = block(CbcGcModBlocks.BLOOD_ANALYZER);
    public static final DeferredItem<Item> MEDICAL_ANALYZER = block(CbcGcModBlocks.MEDICAL_ANALYZER);
    static {
        REGISTRY.addAlias(net.minecraft.resources.ResourceLocation.parse("cbc_gc:bio_workbench_wide"), BIO_WORKBENCH.getId());
    }
    public static final DeferredItem<Item> TEST_TUBE = REGISTRY.register("test_tube",
            () -> new CbcGcTestTubeItem(new Item.Properties().stacksTo(1).fireResistant()));

    public static final DeferredItem<Item> ALUMINUM_HOSE = REGISTRY.register("aluminum_hose", AluminumHoseItem::new);
    public static final DeferredItem<Item> SULFUR_CRYSTAL = REGISTRY.register("sulfur_crystal", SulfurCrystalItem::new);
    public static final DeferredItem<Item> SILICON_CRYSTAL = REGISTRY.register("silicon_crystal", SiliconCrystalItem::new);
    public static final DeferredItem<Item> RAW_BAUXITE = REGISTRY.register("raw_bauxite", RawBauxiteItem::new);
    public static final DeferredItem<Item> ALUMINUM_INGOT = REGISTRY.register("aluminum_ingot", AluminumIngotItem::new);
    public static final DeferredItem<Item> ALUMISILICATE_INGOT = REGISTRY.register("alumisilicate_ingot", AlumisilicateIngotItem::new);
    public static final DeferredItem<Item> ALUMISULFATE_INGOT = REGISTRY.register("alumisulfate_ingot", AlumisulfateIngotItem::new);
    public static final DeferredItem<Item> SALT = REGISTRY.register("salt", SaltItem::new);
    public static final DeferredItem<Item> CYANIDE_DUST = REGISTRY.register("cyanide_dust", CyanideDustItem::new);
    public static final DeferredItem<Item> PHOSPHORUS_DUST = REGISTRY.register("phosphorus_dust", PhosphorusDustItem::new);
    public static final DeferredItem<Item> NITRATE_DUST = REGISTRY.register("nitrate_dust", NitrateDustItem::new);
    public static final DeferredItem<Item> NITRITE_DUST = REGISTRY.register("nitrite_dust", NitriteDustItem::new);
    public static final DeferredItem<Item> QUICKLIME_DUST = REGISTRY.register("quicklime_dust", QuicklimeDustItem::new);
    public static final DeferredItem<Item> CALCIUM_ACETATE = REGISTRY.register("calcium_acetate", CalciumAcetateItem::new);
    public static final DeferredItem<Item> AMMONIUM_CHLORIDE = REGISTRY.register("ammonium_chloride", AmmoniumChlorideItem::new);
    public static final DeferredItem<Item> AMMONIUM_NITRITE_DUST = REGISTRY.register("ammonium_nitrite_dust", AmmoniumNitriteDustItem::new);
    public static final DeferredItem<Item> SULFUR_DUST = REGISTRY.register("sulfur_dust", SulfurDustItem::new);
    public static final DeferredItem<Item> BAUXITE_DUST = REGISTRY.register("bauxite_dust", BauxiteDustItem::new);
    public static final DeferredItem<Item> ALUMINUM_DUST = REGISTRY.register("aluminum_dust", AluminumDustItem::new);

    // Сменные фильтры противогаза. Прочность = время работы: 3600 тиков, то есть три минуты.
    public static final DeferredItem<Item> FILTER_BLOOD = filter("filter_blood", CbcGcFilterGroup.BLOOD);
    public static final DeferredItem<Item> FILTER_ACID = filter("filter_acid", CbcGcFilterGroup.ACID);
    public static final DeferredItem<Item> FILTER_ORGANIC = filter("filter_organic", CbcGcFilterGroup.ORGANIC);
    public static final DeferredItem<Item> FILTER_SIMPLE = filter("filter_simple", CbcGcFilterGroup.SIMPLE);
    public static final DeferredItem<Item> FILTER_UNIVERSAL = filter("filter_universal", CbcGcFilterGroup.UNIVERSAL);
    public static final DeferredItem<Item> FILTER_BIOLOGICAL = filter("filter_biological", CbcGcFilterGroup.BIOLOGICAL);

    /** Портативный анализатор газового поля. */
    public static final DeferredItem<Item> GAS_ANALYZER = REGISTRY.register("gas_analyzer",
        () -> new net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem(new Item.Properties().stacksTo(1)));

    // ОЗК: держит кожу от кислот и напалма, пока вещество не поднялось выше блока ног.
    // Комплект полный: нагрудник, штаны, ботинки и противогаз вместо шлема.
    public static final DeferredItem<Item> HAZMAT_SUIT = REGISTRY.register("hazmat_suit",
        () -> new CbcGcHazmatSuitItem(CbcGcArmorMaterials.HAZMAT, ArmorItem.Type.CHESTPLATE,
            new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(15))));
    public static final DeferredItem<Item> HAZMAT_LEGGINGS = REGISTRY.register("hazmat_leggings",
        () -> new CbcGcHazmatSuitItem(CbcGcArmorMaterials.HAZMAT, ArmorItem.Type.LEGGINGS,
            new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(15))));
    public static final DeferredItem<Item> HAZMAT_BOOTS = REGISTRY.register("hazmat_boots",
        () -> new CbcGcHazmatSuitItem(CbcGcArmorMaterials.HAZMAT, ArmorItem.Type.BOOTS,
            new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(15))));

    // S.E.V.A. — костюм замкнутого цикла. Полный сет с заряженным баллоном в curios-слоте
    // спины закрывает и дыхание (любое вещество), и кожу (кислоты любой глубины).
    // Сплав — дорогой: прочный лист Create + алюминиевый слиток + кремниевый кристалл.
    public static final DeferredItem<Item> SEVA_ALLOY = REGISTRY.register("seva_alloy",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_HELMET = REGISTRY.register("seva_helmet",
        () -> new CbcGcSevaSuitItem(CbcGcArmorMaterials.SEVA, ArmorItem.Type.HELMET,
            new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(37))));
    public static final DeferredItem<Item> SEVA_SUIT = REGISTRY.register("seva_suit",
        () -> new CbcGcSevaSuitItem(CbcGcArmorMaterials.SEVA, ArmorItem.Type.CHESTPLATE,
            new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(37))));
    public static final DeferredItem<Item> SEVA_LEGGINGS = REGISTRY.register("seva_leggings",
        () -> new CbcGcSevaSuitItem(CbcGcArmorMaterials.SEVA, ArmorItem.Type.LEGGINGS,
            new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(37))));
    public static final DeferredItem<Item> SEVA_BOOTS = REGISTRY.register("seva_boots",
        () -> new CbcGcSevaSuitItem(CbcGcArmorMaterials.SEVA, ArmorItem.Type.BOOTS,
            new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(37))));
    // Баллон: предмет блока с полоской воздуха. Носится в curios-слоте спины и работает
    // только с нагрудником S.E.V.A.
    public static final DeferredItem<Item> SEVA_TANK = REGISTRY.register("seva_tank",
        () -> new net.mcreator.cbcgc.create.CbcGcSevaTankItem(CbcGcModBlocks.SEVA_TANK.get(),
            new Item.Properties().stacksTo(1)));

    // Цепочка композитной бронепластины: полуфабрикат -> каркас -> заготовка ->
    // закалённая основа -> готовая плита. Незавершённые предметы — для sequenced
    // assembly Create (стак 1: прогресс хранится на стеке).
    public static final DeferredItem<Item> SEVA_SEMI_PRODUCT = REGISTRY.register("seva_semi_product",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_FRAMEWORK = REGISTRY.register("seva_framework",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_PREFORM = REGISTRY.register("seva_preform",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_QUENCHED_BASE = REGISTRY.register("seva_quenched_base",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_COMPOSITE_PLATE = REGISTRY.register("seva_composite_plate",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_COMPOSITE_PLATE_PASSIVATED = REGISTRY.register("seva_composite_plate_passivated",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_BOLT = REGISTRY.register("seva_bolt",
        () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SEVA_INCOMPLETE_PREFORM = REGISTRY.register("seva_incomplete_preform",
        () -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(
            new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SEVA_INCOMPLETE_PLATE = REGISTRY.register("seva_incomplete_plate",
        () -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(
            new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> HYDROGEN_BUCKET = REGISTRY.register("hydrogen_bucket", HydrogenItem::new);
    public static final DeferredItem<Item> CHLORINE_BUCKET = REGISTRY.register("chlorine_bucket", ChlorineItem::new);
    public static final DeferredItem<Item> SODIUM_BUCKET = REGISTRY.register("sodium_bucket", SodiumItem::new);
    public static final DeferredItem<Item> SALT_WATER_BUCKET = REGISTRY.register("salt_water_bucket", SaltWaterItem::new);
    public static final DeferredItem<Item> BRINE_BUCKET = REGISTRY.register("brine_bucket", BrineItem::new);
    public static final DeferredItem<Item> BLEACH_BUCKET = REGISTRY.register("bleach_bucket", BleachItem::new);
    public static final DeferredItem<Item> APPLE_JUICE_BUCKET = REGISTRY.register("apple_juice_bucket", AppleJuiceItem::new);
    public static final DeferredItem<Item> VINEGAR_BUCKET = REGISTRY.register("vinegar_bucket", VinegarItem::new);
    public static final DeferredItem<Item> AMYGDALIN_BUCKET = REGISTRY.register("amygdalin_bucket", AmygdalinItem::new);
    public static final DeferredItem<Item> METHANOL_BUCKET = REGISTRY.register("methanol_bucket", MethanolItem::new);
    public static final DeferredItem<Item> WOOD_ALCOHOL_BUCKET = REGISTRY.register("wood_alcohol_bucket", WoodAlcoholItem::new);
    public static final DeferredItem<Item> URINE_BUCKET = REGISTRY.register("urine_bucket", UrineItem::new);
    public static final DeferredItem<Item> AMMONIA_BUCKET = REGISTRY.register("ammonia_bucket", AmmoniaItem::new);
    public static final DeferredItem<Item> COMBUSTION_GEL_BUCKET = REGISTRY.register("combustion_gel_bucket", CombustionGelItem::new);
    public static final DeferredItem<Item> METHYLAMINE_BUCKET = REGISTRY.register("methylamine_bucket", MethylamineItem::new);
    public static final DeferredItem<Item> HYDROCHLORIC_ACID_BUCKET = REGISTRY.register("hydrochloric_acid_bucket", HydrochloricAcidItem::new);
    public static final DeferredItem<Item> PSEUDOEPHEDRINE_BUCKET = REGISTRY.register("pseudoephedrine_bucket", PseudoephedrineItem::new);
    public static final DeferredItem<Item> SULFUR_DIOXIDE_BUCKET = REGISTRY.register("sulfur_dioxide_bucket", SulfurDioxideItem::new);
    public static final DeferredItem<Item> HYDROGEN_SULFITE_BUCKET = REGISTRY.register("hydrogen_sulfite_bucket", HydrogenSulfiteItem::new);
    public static final DeferredItem<Item> THIODIGLYCOL_BUCKET = REGISTRY.register("thiodiglycol_bucket", ThiodiglycolItem::new);
    public static final DeferredItem<Item> SODIUM_ACETATE_BUCKET = REGISTRY.register("sodium_acetate_bucket", SodiumAcetateItem::new);
    public static final DeferredItem<Item> NEUTRALIZED_ACID_BUCKET = REGISTRY.register("neutralized_acid_bucket", NeutralizedAcidItem::new);
    public static final DeferredItem<Item> NITRIC_ACID_BUCKET = REGISTRY.register("nitric_acid_bucket", NitricAcidItem::new);
    public static final DeferredItem<Item> DISTILLED_WATER_BUCKET = REGISTRY.register("distilled_water_bucket", DistilledWaterItem::new);
    public static final DeferredItem<Item> SODIUM_HYDROXIDE_BUCKET = REGISTRY.register("sodium_hydroxide_bucket", SodiumHydroxideItem::new);
    public static final DeferredItem<Item> SOAP_BUCKET = REGISTRY.register("soap_bucket", SoapItem::new);
    public static final DeferredItem<Item> OLEIC_ACID_BUCKET = REGISTRY.register("oleic_acid_bucket", OleicAcidItem::new);
    public static final DeferredItem<Item> GLYCEROL_BUCKET = REGISTRY.register("glycerol_bucket", GlycerolItem::new);
    public static final DeferredItem<Item> ACETIC_ACID_BUCKET = REGISTRY.register("acetic_acid_bucket", AceticAcidItem::new);
    public static final DeferredItem<Item> ACETONE_BUCKET = REGISTRY.register("acetone_bucket", AcetoneItem::new);
    public static final DeferredItem<Item> FORMALDEHYDE_BUCKET = REGISTRY.register("formaldehyde_bucket", FormaldehydeItem::new);
    public static final DeferredItem<Item> HYDROGEN_PEROXIDE_BUCKET = REGISTRY.register("hydrogen_peroxide_bucket", HydrogenPeroxideItem::new);
    public static final DeferredItem<Item> ACETONE_PEROXIDE_BUCKET = REGISTRY.register("acetone_peroxide_bucket", AcetonePeroxideItem::new);
    public static final DeferredItem<Item> NITROGEN_BUCKET = REGISTRY.register("nitrogen_bucket", NitrogenItem::new);

    // Вёдра боевых отравляющих веществ. Ведро получается наполнением из крана
    // (или из жидкости в чаше), отдельные рецепты на create:filling для них не нужны.
    public static final DeferredItem<Item> AMMONIUM_NITRATE_BUCKET = REGISTRY.register("ammonium_nitrate_bucket", AmmoniumNitrateItem::new);
    public static final DeferredItem<Item> CHLORINE_CYANIDE_BUCKET = REGISTRY.register("chlorine_cyanide_bucket", ChlorineCyanideItem::new);
    public static final DeferredItem<Item> CARBON_MONOXIDE_BUCKET = REGISTRY.register("carbon_monoxide_bucket", CarbonMonoxideItem::new);
    public static final DeferredItem<Item> HYDROGEN_CYANIDE_BUCKET = REGISTRY.register("hydrogen_cyanide_bucket", HydrogenCyanideItem::new);
    public static final DeferredItem<Item> PHOSGENE_BUCKET = REGISTRY.register("phosgene_bucket", PhosgeneItem::new);
    public static final DeferredItem<Item> MUSTARD_GAS_BUCKET = REGISTRY.register("mustard_gas_bucket", MustardGasItem::new);
    public static final DeferredItem<Item> CHLOROFORM_BUCKET = REGISTRY.register("chloroform_bucket", ChloroformItem::new);
    public static final DeferredItem<Item> AMMONIUM_ACETATE_BUCKET = REGISTRY.register("ammonium_acetate_bucket", AmmoniumAcetateItem::new);
    public static final DeferredItem<Item> OXYGEN_BUCKET = REGISTRY.register("oxygen_bucket", OxygenItem::new);
    public static final DeferredItem<Item> NAPALM_BUCKET = REGISTRY.register("napalm_bucket", NapalmItem::new);
    public static final DeferredItem<Item> CRYSTAL_BLUE_BUCKET = REGISTRY.register("crystal_blue_bucket", CrystalBlueItem::new);
    public static final DeferredItem<Item> SULFURIC_ACID_BUCKET = REGISTRY.register("sulfuric_acid_bucket", SulfuricAcidItem::new);
    public static final DeferredItem<Item> METHANE_BUCKET = REGISTRY.register("methane_bucket", MethaneItem::new);
    public static final DeferredItem<Item> DETERGENT_BUCKET = REGISTRY.register("detergent_bucket", DetergentItem::new);
    public static final DeferredItem<Item> NITROGLYCERIN_BUCKET = REGISTRY.register("nitroglycerin_bucket", NitroglycerinItem::new);
    public static final DeferredItem<Item> PERACETIC_ACID_BUCKET = REGISTRY.register("peracetic_acid_bucket", PeraceticAcidItem::new);

    public static final DeferredItem<Item> FLAMETHROWER = REGISTRY.register("flamethrower",
            net.mcreator.cbcgc.item.CbcGcFlamethrowerItem::new);

    // --- Био-верстак: компоненты корпуса и проба патогена (MVP) ---
    public static final DeferredItem<Item> ORGANIC_CONCENTRATE = REGISTRY.register("organic_concentrate",()->new Item(new Item.Properties()));
    public static final DeferredItem<Item> PATHOGEN_MODULE = REGISTRY.register("pathogen_module", net.mcreator.cbcgc.item.CbcGcModuleItem::new);
    public static final DeferredItem<Item> BASIC_AMINO_ACID_KIT = bioKit("basic_amino_acid_kit", true, net.mcreator.cbcgc.bio.CbcGcBioQuality.BASIC);
    public static final DeferredItem<Item> PURIFIED_AMINO_ACID_KIT = bioKit("purified_amino_acid_kit", true, net.mcreator.cbcgc.bio.CbcGcBioQuality.PURIFIED);
    public static final DeferredItem<Item> PRECISION_AMINO_ACID_KIT = bioKit("precision_amino_acid_kit", true, net.mcreator.cbcgc.bio.CbcGcBioQuality.PRECISION);
    public static final DeferredItem<Item> BASIC_NUCLEOTIDE_KIT = bioKit("basic_nucleotide_kit", false, net.mcreator.cbcgc.bio.CbcGcBioQuality.BASIC);
    public static final DeferredItem<Item> PURIFIED_NUCLEOTIDE_KIT = bioKit("purified_nucleotide_kit", false, net.mcreator.cbcgc.bio.CbcGcBioQuality.PURIFIED);
    public static final DeferredItem<Item> PRECISION_NUCLEOTIDE_KIT = bioKit("precision_nucleotide_kit", false, net.mcreator.cbcgc.bio.CbcGcBioQuality.PRECISION);
    public static final DeferredItem<Item> GENOME_DSDNA = REGISTRY.register("genome_dsdna",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.GENOME, "dsdna",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> GENOME_SSRNA_PLUS = REGISTRY.register("genome_ssrna_plus",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.GENOME, "ssrna_plus",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> CAPSID_ICOSAHEDRAL = REGISTRY.register("capsid_icosahedral",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.CAPSID, "icosahedral",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> CAPSID_HELICAL = REGISTRY.register("capsid_helical",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.CAPSID, "helical",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ENVELOPE_NAKED = REGISTRY.register("envelope_naked",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.ENVELOPE, "naked",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ENVELOPE_LIPID = REGISTRY.register("envelope_lipid",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.ENVELOPE, "lipid",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SURFACE_CLASSIC = REGISTRY.register("surface_classic",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.SURFACE, "classic",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SURFACE_ENZYMATIC = REGISTRY.register("surface_enzymatic",
            () -> new CbcGcChassisItem(CbcGcChassisItem.SlotType.SURFACE, "enzymatic",
                    new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> PATHOGEN_SAMPLE = REGISTRY.register("pathogen_sample",
            () -> new CbcGcPathogenItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> GENOME_SSDNA = chassis("genome_ssdna",CbcGcChassisItem.SlotType.GENOME,"ssdna");
    public static final DeferredItem<Item> GENOME_DSRNA = chassis("genome_dsrna",CbcGcChassisItem.SlotType.GENOME,"dsrna");
    public static final DeferredItem<Item> GENOME_SSRNA_MINUS = chassis("genome_ssrna_minus",CbcGcChassisItem.SlotType.GENOME,"ssrna_minus");
    public static final DeferredItem<Item> GENOME_SSRNA_RT = chassis("genome_ssrna_rt",CbcGcChassisItem.SlotType.GENOME,"ssrna_rt");
    public static final DeferredItem<Item> CAPSID_BULLET = chassis("capsid_bullet",CbcGcChassisItem.SlotType.CAPSID,"bullet");
    public static final DeferredItem<Item> CAPSID_BRICK = chassis("capsid_brick",CbcGcChassisItem.SlotType.CAPSID,"brick");
    public static final DeferredItem<Item> CAPSID_CONICAL = chassis("capsid_conical",CbcGcChassisItem.SlotType.CAPSID,"conical");
    public static final DeferredItem<Item> CAPSID_PLEOMORPHIC = chassis("capsid_pleomorphic",CbcGcChassisItem.SlotType.CAPSID,"pleomorphic");
    public static final DeferredItem<Item> ENVELOPE_DOUBLE_LAYER = chassis("envelope_double_layer",CbcGcChassisItem.SlotType.ENVELOPE,"double_layer");
    public static final DeferredItem<Item> ENVELOPE_PSEUDO = chassis("envelope_pseudo",CbcGcChassisItem.SlotType.ENVELOPE,"pseudo");
    public static final DeferredItem<Item> SURFACE_DOUBLE_LOCK = chassis("surface_double_lock",CbcGcChassisItem.SlotType.SURFACE,"double_lock");
    public static final DeferredItem<Item> SURFACE_GLYCAN = chassis("surface_glycan",CbcGcChassisItem.SlotType.SURFACE,"glycan");

    private static DeferredItem<Item> chassis(String name,CbcGcChassisItem.SlotType slot,String variant) {
        return REGISTRY.register(name,()->new CbcGcChassisItem(slot,variant,new Item.Properties().stacksTo(1)));
    }

    private static DeferredItem<Item> block(DeferredHolder<Block, Block> block) {
        return REGISTRY.register(block.getId().getPath(), id -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static DeferredItem<Item> bioKit(String name, boolean amino, net.mcreator.cbcgc.bio.CbcGcBioQuality quality) {
        return REGISTRY.register(name, () -> new net.mcreator.cbcgc.item.CbcGcBioKitItem(amino
                ? net.mcreator.cbcgc.item.CbcGcBioKitItem.Kind.AMINO
                : net.mcreator.cbcgc.item.CbcGcBioKitItem.Kind.NUCLEOTIDE, quality));
    }

    private static DeferredItem<Item> filter(String name, CbcGcFilterGroup group) {
        return REGISTRY.registerItem(name, properties -> new CbcGcGasFilterItem(
            properties.stacksTo(1).durability(CbcGcGasMaskFilters.FILTER_MAX_DAMAGE), group));
    }
}
