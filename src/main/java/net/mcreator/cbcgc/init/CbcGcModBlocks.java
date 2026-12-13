package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcAgentBlock;
import net.mcreator.cbcgc.block.CbcGcBioWorkbenchBlock;
import net.mcreator.cbcgc.block.CbcGcReactionFluidBlock;
import net.mcreator.cbcgc.block.CbcGcReactiveAgentBlock;
import net.mcreator.cbcgc.block.PseudoephedrineBlock;
import net.mcreator.cbcgc.create.AluminumBasinBlock;
import net.mcreator.cbcgc.create.AluminumMixerBlock;
import net.mcreator.cbcgc.create.CbcGcPharmaBlock;
import net.mcreator.cbcgc.create.CbcGcPharmaStation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class CbcGcModBlocks {
    public static final DeferredRegister<Block> REGISTRY =
            DeferredRegister.create(Registries.BLOCK, CbcGcMod.MODID);

    // Базовые блоки
    public static final DeferredHolder<Block,Block> MEDICAL_COUCH=REGISTRY.register("medical_couch",
            ()->new net.mcreator.cbcgc.block.CbcGcCouchBlock(BlockBehaviour.Properties.of().strength(1.5F)
                    .sound(SoundType.WOOL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredHolder<Block,Block> IV_DRIP=REGISTRY.register("iv_drip",
            ()->new net.mcreator.cbcgc.block.CbcGcDripBlock(BlockBehaviour.Properties.of().strength(1F)
                    .sound(SoundType.METAL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredHolder<Block,Block> AUTOCLAVE=station(CbcGcPharmaStation.AUTOCLAVE);
    public static final DeferredHolder<Block,Block> PHARMA_REACTOR=station(CbcGcPharmaStation.REACTOR);
    public static final DeferredHolder<Block,Block> TABLET_PRESS=station(CbcGcPharmaStation.PRESS);
    public static final DeferredHolder<Block,Block> PHARMA_PACKER=station(CbcGcPharmaStation.PACKER);
    private static DeferredHolder<Block,Block> station(CbcGcPharmaStation station) {
        return REGISTRY.register(station.blockId,()->new CbcGcPharmaBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F)
                .noOcclusion().requiresCorrectToolForDrops(),station));
    }
    public static final DeferredHolder<Block,Block> FILTER_BASIN=REGISTRY.register("filter_basin",
            ()->new net.mcreator.cbcgc.create.CbcGcFilterBasinBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F)
                    .noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> FILTERED_WATER=createFluidBlock("filtered_water",CbcGcModFluids.FILTERED_WATER);
    public static final DeferredHolder<Block,Block> STARCH_PASTE=createFluidBlock("starch_paste",CbcGcModFluids.STARCH_PASTE);
    public static final DeferredHolder<Block,Block> COATING_SOLUTION=createFluidBlock("coating_solution",CbcGcModFluids.COATING_SOLUTION);
    public static final DeferredHolder<Block,Block> TRANEXAMIC_ACID_SOLUTION=createFluidBlock("tranexamic_acid_solution",CbcGcModFluids.TRANEXAMIC_ACID_SOLUTION);
    public static final DeferredHolder<Block,Block> ONDANSETRON_SOLUTION=createFluidBlock("ondansetron_solution",CbcGcModFluids.ONDANSETRON_SOLUTION);
    public static final DeferredHolder<Block,Block> PARACETAMOL_SOLUTION=createFluidBlock("paracetamol_solution",CbcGcModFluids.PARACETAMOL_SOLUTION);
    public static final DeferredHolder<Block,Block> ALUMINUM_CASING=REGISTRY.register("aluminum_casing",
            ()->new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .sound(SoundType.METAL).strength(3F,12F).requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> ROCK_SALT_ORE=REGISTRY.register("rock_salt_ore",
            ()->new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .sound(SoundType.STONE).strength(3F,3F).requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> DEEPSLATE_ROCK_SALT_ORE=REGISTRY.register("deepslate_rock_salt_ore",
            ()->new Block(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE)
                    .sound(SoundType.DEEPSLATE).strength(4.5F,3F).requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> MOLECULAR_ANALYZER=REGISTRY.register("molecular_analyzer",
            ()->new net.mcreator.cbcgc.block.CbcGcMolecularAnalyzerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> IMMUNE_STATION=REGISTRY.register("immune_station",
            ()->new net.mcreator.cbcgc.block.CbcGcReferenceStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().requiresCorrectToolForDrops(),
                    ()->net.mcreator.cbcgc.create.CbcGcBlockEntities.IMMUNE_STATION.get()));
    public static final DeferredHolder<Block,Block> REFERENCE_STATION=REGISTRY.register("reference_station",
            ()->new net.mcreator.cbcgc.block.CbcGcReferenceStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> UV_LAMP=REGISTRY.register("uv_lamp",
            ()->new net.mcreator.cbcgc.block.CbcGcUvLampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(2F,6F).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(state->state.getValue(net.mcreator.cbcgc.block.CbcGcUvLampBlock.LIT)?2:0)));
    public static final DeferredHolder<Block,Block> BLOOD_ANALYZER = REGISTRY.register("blood_analyzer",
            () -> new net.mcreator.cbcgc.block.CbcGcBloodAnalyzerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block,Block> MEDICAL_ANALYZER = REGISTRY.register("medical_analyzer",
            () -> new net.mcreator.cbcgc.block.CbcGcMedicalAnalyzerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block, Block> FLAME_STAND = REGISTRY.register("flame_stand",
            () -> new net.mcreator.cbcgc.block.CbcGcFlameStandBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3F,6F).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block, Block> CHARRED_LOG = REGISTRY.register("charred_log",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).sound(SoundType.WOOD).strength(1.5F)));
    public static final DeferredHolder<Block, Block> CHARRED_PLANKS = REGISTRY.register("charred_planks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.WOOD).strength(1F)));
    public static final DeferredHolder<Block, Block> DUST = REGISTRY.register("dust",
            () -> new Block(BlockBehaviour.Properties.of().sound(SoundType.SAND).strength(1.0f)));

    public static final DeferredHolder<Block, Block> BAUXITE_ORE = REGISTRY.register("bauxite_ore",
            () -> new Block(BlockBehaviour.Properties.of().sound(SoundType.STONE).strength(3.0f, 3.0f).requiresCorrectToolForDrops()));

    public static final DeferredHolder<Block, Block> DEEPSLATE_BAUXITE_ORE = REGISTRY.register("deepslate_bauxite_ore",
            () -> new Block(BlockBehaviour.Properties.of().sound(SoundType.DEEPSLATE).strength(4.5f, 3.0f).requiresCorrectToolForDrops()));

    public static final DeferredHolder<Block, Block> ALUMINUM_BLOCK = REGISTRY.register("aluminum_block",
            () -> new Block(BlockBehaviour.Properties.of().sound(SoundType.METAL).strength(5.0f, 6.0f).requiresCorrectToolForDrops()));

    // Чаша на 4 слота жидкости (вместо двух у Basin Create) и миксер под неё.
    // Свойства блоков скопированы у Create реверсом AllBlocks.
    // Basin: strength(1.25f, 3.0f) + sound(NETHERITE_BLOCK) + mapColor(COLOR_GRAY) + pickaxeOnly.
    public static final DeferredHolder<Block, Block> ALUMINUM_BASIN = REGISTRY.register("aluminum_basin",
            () -> new AluminumBasinBlock(BlockBehaviour.Properties.of()
                    .strength(1.25f, 3.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .mapColor(MapColor.COLOR_GRAY)
                    .requiresCorrectToolForDrops()));

    // Aluminum housing; kinetic behaviour and processing capacity remain unchanged.
    public static final DeferredHolder<Block, Block> ALUMINUM_MIXER = REGISTRY.register("aluminum_mixer",
            () -> new AluminumMixerBlock(BlockBehaviour.Properties.of()
                    .strength(1.5f, 6.0f)
                    .sound(SoundType.METAL)
                    .mapColor(MapColor.METAL)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    // Баллон S.E.V.A.: свойства незеритного баллона Create (SharedProperties.softMetal —
    // reverse AllBlocks: strength(1f, 3f) + sound(NETHERITE_BLOCK) + pickaxeOnly).
    // Заряжается от вращения как баллон Create, снимается ПКМ в curios-слот спины.
    public static final DeferredHolder<Block, Block> SEVA_TANK = REGISTRY.register("seva_tank",
            () -> new net.mcreator.cbcgc.create.CbcGcSevaTankBlock(BlockBehaviour.Properties.of()
                    .strength(1.0f, 3.0f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()));

    /** Био-верстак: конструктор патогена. */
    public static final DeferredHolder<Block, Block> BIO_WORKBENCH = REGISTRY.register("bio_workbench",
            () -> new CbcGcBioWorkbenchBlock(BlockBehaviour.Properties.of()
                    .strength(3.5f, 6.0f)
                    .noOcclusion()
                    .sound(SoundType.METAL)
                    .mapColor(MapColor.COLOR_GRAY)
                    .requiresCorrectToolForDrops()));

    // Both footprints used the same controller NBT and facing.
    static {
        REGISTRY.addAlias(net.minecraft.resources.ResourceLocation.parse("cbc_gc:bio_workbench_wide"), BIO_WORKBENCH.getId());
    }

    public static final DeferredHolder<Block, Block> BIO_WORKBENCH_PART = REGISTRY.register("bio_workbench_part",
            () -> new net.mcreator.cbcgc.block.CbcGcBioWorkbenchPartBlock(BlockBehaviour.Properties.of()
                    .strength(3.5f, 6.0f).sound(SoundType.METAL).noOcclusion().noLootTable()));

    private static DeferredHolder<Block, Block> createFluidBlock(String name, Supplier<? extends FlowingFluid> fluidSupplier) {
        // randomTicks: обычные жидкости тоже должны запускать реакции, если к ним притекла
        // кислота. Обработчик сразу выходит для нереактивных веществ, так что цена — один
        // HashSet-поиск на случайный тик.
        return REGISTRY.register(name, () -> new CbcGcReactionFluidBlock(fluidSupplier.get(),
            BlockBehaviour.Properties.of().noCollission().strength(100.0F).noLootTable().randomTicks()));
    }

    /**
     * Блок-жидкость боевого отравляющего вещества: то же самое, что и обычная жидкость мода,
     * но с отравлением окунувшегося. Ключ вещества нужен {@link CbcGcAgentBlock}, чтобы
     * блок знал, какое именно вещество из него вышло.
     */
    private static DeferredHolder<Block, Block> createAgentBlock(String name, Supplier<? extends FlowingFluid> fluidSupplier, String agentKey) {
        return REGISTRY.register(name, () -> new CbcGcAgentBlock(fluidSupplier, agentKey));
    }

    /**
     * Блок-лужа вещества, реагирующего на огонь: напалм загорается, нитроглицерин детонирует.
     *
     * <p>Отдельный метод нужен из-за одного свойства состояния, {@code burning}. Состояния
     * объявляются до регистрации блока, поэтому добавить флаг «посторонним» способом нельзя,
     * а объявлять его у всех восемнадцати веществ означало бы дописать вторую ветку в файлы
     * описаний восемнадцати блоков, из которых флагом пользовались бы два. Здесь флаг есть
     * ровно у тех двух, кому он что-то говорит.
     */
    private static DeferredHolder<Block, Block> createReactiveAgentBlock(String name, Supplier<? extends FlowingFluid> fluidSupplier, String agentKey) {
        return REGISTRY.register(name, () -> new CbcGcReactiveAgentBlock(fluidSupplier, agentKey));
    }

    // Блоки жидкостей
    public static final DeferredHolder<Block, Block> ACETIC_ACID = createFluidBlock("acetic_acid", CbcGcModFluids.ACETIC_ACID);
    public static final DeferredHolder<Block, Block> ACETONE = createFluidBlock("acetone", CbcGcModFluids.ACETONE);
    // Ацетонпероксид стоит среди остальных блоков жидкостей, но реагирующий: он единственный,
    // кому огонь не обязателен — см. Reaction#DETONATE_ON_DISTURB.
    public static final DeferredHolder<Block, Block> ACETONE_PEROXIDE = createReactiveAgentBlock("acetone_peroxide", CbcGcModFluids.ACETONE_PEROXIDE, "acetone_peroxide");
    public static final DeferredHolder<Block, Block> AMMONIA = createFluidBlock("ammonia", CbcGcModFluids.AMMONIA);
    public static final DeferredHolder<Block, Block> AMMONIUM_NITRATE = createAgentBlock("ammonium_nitrate", CbcGcModFluids.AMMONIUM_NITRATE, "ammonium_nitrate");
    public static final DeferredHolder<Block, Block> AMYGDALIN = createFluidBlock("amygdalin", CbcGcModFluids.AMYGDALIN);
    public static final DeferredHolder<Block, Block> APPLE_JUICE = createFluidBlock("apple_juice", CbcGcModFluids.APPLE_JUICE);
    public static final DeferredHolder<Block, Block> BLEACH = createFluidBlock("bleach", CbcGcModFluids.BLEACH);
    public static final DeferredHolder<Block, Block> BRINE = createFluidBlock("brine", CbcGcModFluids.BRINE);
    public static final DeferredHolder<Block, Block> CARBON_MONOXIDE = createAgentBlock("carbon_monoxide", CbcGcModFluids.CARBON_MONOXIDE, "carbon_monoxide");
    public static final DeferredHolder<Block, Block> CHLORINE = createAgentBlock("chlorine", CbcGcModFluids.CHLORINE, "chlorine");
    public static final DeferredHolder<Block, Block> CHLORINE_CYANIDE = createAgentBlock("chlorine_cyanide", CbcGcModFluids.CHLORINE_CYANIDE, "chlorine_cyanide");
    public static final DeferredHolder<Block, Block> COMBUSTION_GEL = createFluidBlock("combustion_gel", CbcGcModFluids.COMBUSTION_GEL);
    public static final DeferredHolder<Block, Block> DISTILLED_WATER = createFluidBlock("distilled_water", CbcGcModFluids.DISTILLED_WATER);
    public static final DeferredHolder<Block, Block> FORMALDEHYDE = createFluidBlock("formaldehyde", CbcGcModFluids.FORMALDEHYDE);
    public static final DeferredHolder<Block, Block> GLYCEROL = createFluidBlock("glycerol", CbcGcModFluids.GLYCEROL);
    public static final DeferredHolder<Block, Block> HYDROCHLORIC_ACID = createFluidBlock("hydrochloric_acid", CbcGcModFluids.HYDROCHLORIC_ACID);
    public static final DeferredHolder<Block, Block> HYDROGEN = createFluidBlock("hydrogen", CbcGcModFluids.HYDROGEN);
    public static final DeferredHolder<Block, Block> HYDROGEN_CYANIDE = createAgentBlock("hydrogen_cyanide", CbcGcModFluids.HYDROGEN_CYANIDE, "hydrogen_cyanide");
    public static final DeferredHolder<Block, Block> HYDROGEN_PEROXIDE = createFluidBlock("hydrogen_peroxide", CbcGcModFluids.HYDROGEN_PEROXIDE);
    public static final DeferredHolder<Block, Block> HYDROGEN_SULFITE = createFluidBlock("hydrogen_sulfite", CbcGcModFluids.HYDROGEN_SULFITE);
    public static final DeferredHolder<Block, Block> METHANOL = createFluidBlock("methanol", CbcGcModFluids.METHANOL);
    public static final DeferredHolder<Block, Block> METHYLAMINE = createFluidBlock("methylamine", CbcGcModFluids.METHYLAMINE);
    public static final DeferredHolder<Block, Block> MUSTARD_GAS = createAgentBlock("mustard_gas", CbcGcModFluids.MUSTARD_GAS, "mustard_gas");
    public static final DeferredHolder<Block, Block> NEUTRALIZED_ACID = createFluidBlock("neutralized_acid", CbcGcModFluids.NEUTRALIZED_ACID);
    public static final DeferredHolder<Block, Block> NITRIC_ACID = createFluidBlock("nitric_acid", CbcGcModFluids.NITRIC_ACID);
    public static final DeferredHolder<Block, Block> NITROGEN = createFluidBlock("nitrogen", CbcGcModFluids.NITROGEN);
    public static final DeferredHolder<Block, Block> OLEIC_ACID = createFluidBlock("oleic_acid", CbcGcModFluids.OLEIC_ACID);
    public static final DeferredHolder<Block, Block> PHOSGENE = createAgentBlock("phosgene", CbcGcModFluids.PHOSGENE, "phosgene");
    public static final DeferredHolder<Block, Block> PSEUDOEPHEDRINE = REGISTRY.register("pseudoephedrine",
            () -> new PseudoephedrineBlock(CbcGcModFluids.PSEUDOEPHEDRINE));
    public static final DeferredHolder<Block, Block> SALT_WATER = createFluidBlock("salt_water", CbcGcModFluids.SALT_WATER);
    public static final DeferredHolder<Block, Block> SOAP = createFluidBlock("soap", CbcGcModFluids.SOAP);
    public static final DeferredHolder<Block, Block> SODIUM_ACETATE = createFluidBlock("sodium_acetate", CbcGcModFluids.SODIUM_ACETATE);
    public static final DeferredHolder<Block, Block> SODIUM = createFluidBlock("sodium", CbcGcModFluids.SODIUM);
    public static final DeferredHolder<Block, Block> SODIUM_HYDROXIDE = createFluidBlock("sodium_hydroxide", CbcGcModFluids.SODIUM_HYDROXIDE);
    public static final DeferredHolder<Block, Block> SULFUR_DIOXIDE = createFluidBlock("sulfur_dioxide", CbcGcModFluids.SULFUR_DIOXIDE);
    public static final DeferredHolder<Block, Block> THIODIGLYCOL = createFluidBlock("thiodiglycol", CbcGcModFluids.THIODIGLYCOL);
    public static final DeferredHolder<Block, Block> URINE = createFluidBlock("urine", CbcGcModFluids.URINE);
    public static final DeferredHolder<Block, Block> VINEGAR = createFluidBlock("vinegar", CbcGcModFluids.VINEGAR);
    public static final DeferredHolder<Block, Block> WOOD_ALCOHOL = createFluidBlock("wood_alcohol", CbcGcModFluids.WOOD_ALCOHOL);
    public static final DeferredHolder<Block, Block> CHLOROFORM = createAgentBlock("chloroform", CbcGcModFluids.CHLOROFORM, "chloroform");
    public static final DeferredHolder<Block, Block> AMMONIUM_ACETATE = createAgentBlock("ammonium_acetate", CbcGcModFluids.AMMONIUM_ACETATE, "ammonium_acetate");
    public static final DeferredHolder<Block, Block> OXYGEN = createAgentBlock("oxygen", CbcGcModFluids.OXYGEN, "oxygen");
    public static final DeferredHolder<Block, Block> NAPALM = createReactiveAgentBlock("napalm", CbcGcModFluids.NAPALM, "napalm");
    public static final DeferredHolder<Block, Block> CRYSTAL_BLUE = createAgentBlock("crystal_blue", CbcGcModFluids.CRYSTAL_BLUE, "crystal_blue");
    public static final DeferredHolder<Block, Block> SULFURIC_ACID = createAgentBlock("sulfuric_acid", CbcGcModFluids.SULFURIC_ACID, "sulfuric_acid");
    public static final DeferredHolder<Block, Block> METHANE = createAgentBlock("methane", CbcGcModFluids.METHANE, "methane");
    public static final DeferredHolder<Block, Block> DETERGENT = createAgentBlock("detergent", CbcGcModFluids.DETERGENT, "detergent");
    public static final DeferredHolder<Block, Block> NITROGLYCERIN = createReactiveAgentBlock("nitroglycerin", CbcGcModFluids.NITROGLYCERIN, "nitroglycerin");
    public static final DeferredHolder<Block, Block> PERACETIC_ACID = createAgentBlock("peracetic_acid", CbcGcModFluids.PERACETIC_ACID, "peracetic_acid");
}
