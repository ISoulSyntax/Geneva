package net.mcreator.cbcgc.create;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.resources.ResourceLocation;

/**
 * Наши собственные partial-модели для цинкового миксера.
 *
 * <p>Create рисует вал и венчик через {@code AllPartialModels}, то есть через модели
 * {@code create:block/mechanical_mixer/...}. Взять их можно было бы и так, но у Create венчик
 * собран из четырёх тонких плоских quad-ов с альфой в текстуре. Свои модели дают сплошную
 * геометрию с непрозрачной текстурой и нужный вид: две крупные лопасти вместо четырёх плоских.
 *
 * <h2>Почему нужен {@link #warmUp()}</h2>
 *
 * <p>У Flywheel жёсткий контракт на время жизни {@code PartialModel} (см. его javadoc):
 * «Creating a PartialModel will make Minecraft automatically load the associated
 * modelLocation. Once Minecraft has finished baking all models, all PartialModels will have
 * their bakedModel fields populated». Механика такая:
 *
 * <ul>
 *   <li>{@code PartialModelEventHandler.onRegisterAdditional} на {@code ModelEvent.RegisterAdditional}
 *       регистрирует в загрузчике моделей все ключи из {@code PartialModel.ALL};</li>
 *   <li>{@code onBakingCompleted} на {@code ModelEvent.BakingCompleted} проставляет уже испечённые
 *       модели и выставляет {@code populateOnInit = true};</li>
 *   <li>любой {@code PartialModel}, созданный <em>после</em> этого момента, попадает в конструктор
 *       уже с {@code populateOnInit == true} и немедленно спрашивает у {@code ModelManager} модель,
 *       которая никогда не была зарегистрирована на шаге 1, а значит и не была испечена.</li>
 * </ul>
 *
 * <p>Если это произойдёт, {@code bakedModel} окажется моделью-заглушкой, и в мире венчик и
 * шестерёнка отрисуются чёрно-розовой шахматкой (missing texture), хотя в инвентаре та же самая
 * модель выглядит нормально - там она печётся обычным путём, как модель предмета. Именно это и
 * наблюдалось: {@link AluminumMixerVisual} - единственное место, где эти константы читались, то
 * есть они инициализировались в момент создания визуала, уже после пекания.
 *
 * <p>Поэтому {@link #warmUp()} дёргается из конструктора мода: это гарантированно раньше любого
 * {@code ModelEvent.RegisterAdditional}, в том числе на последующих перезагрузках ресурсов
 * (F3+T, смена датапака) - {@code PartialModel.ALL} к тому моменту уже заполнен.
 *
 * <p>Класс только клиентский: {@link PartialModel} тянет за собой рендер, поэтому его нельзя
 * грузить на выделенном сервере. Он лежит в {@code create} рядом с остальным клиентским
 * рендером, а обращается к нему мод только под {@code FMLEnvironment.dist == Dist.CLIENT}.
 */
public final class CbcGcPartialModels {
    public static final PartialModel FILTER_BASIN_ROTOR=of("block/filter_basin/rotor");
    public static final PartialModel FILTER_BASIN_SHAFT=of("block/filter_basin/shaft");
    static final PartialModel MICROSCOPE=of("block/medical_analyzer/moving");
    static final PartialModel OPTICAL_HEAD=of("block/molecular_analyzer/moving");
    static final PartialModel CENTRIFUGE=of("block/blood_analyzer/moving");
    static final PartialModel FLASK=of("block/reference_station/moving");
    public static final PartialModel AMPOULE_PRESS=of("block/immune_station/moving");
    static final PartialModel REFERENCE_SHAFT=of("block/reference_station/shaft");
    private static final PartialModel AUTOCLAVE_VALVE=of("block/autoclave/moving");
    private static final PartialModel REACTOR_DRUM=of("block/pharma_reactor/moving");
    private static final PartialModel TABLET_RAM=of("block/tablet_press/moving");
    private static final PartialModel PACKING_SLIDE=of("block/pharma_packer/moving");
    public static PartialModel movingPart(CbcGcPharmaStation station) {
        return switch(station) {
            case AUTOCLAVE -> AUTOCLAVE_VALVE;
            case REACTOR -> REACTOR_DRUM;
            case PRESS -> TABLET_RAM;
            case PACKER -> PACKING_SLIDE;
        };
    }

    /**
     * Шестерёнка без вала: ступица, четыре спицы и восемь зубьев, всё непрозрачное.
     * Зазоры между спицами настоящие, геометрические, поэтому сквозь них видно мир.
     */
    public static final PartialModel ALUMINUM_MIXER_COG =
            of("block/aluminum_mixer/cog");

    /**
     * Венчик: ступица и две крупные сплошные лопасти, непрозрачные.
     */
    public static final PartialModel ALUMINUM_MIXER_HEAD =
            of("block/aluminum_mixer/head");

    /**
     * Непрозрачный куб хлора для JEI-категории закалки. Текстуры жидкостей мода
     * полупрозрачные (16×512, alpha 1–254), а поток воздуха в JEI рисует их с
     * блендингом — куб «просвечивал». Здесь отдельная непрозрачная текстура
     * {@code chlorine_display} и обычная кубическая модель.
     */
    public static final PartialModel CHLORINE_DISPLAY =
            of("block/chlorine_display");

    public static final PartialModel BIO_BODY = of("block/bio_lab/body");
    public static final PartialModel BIO_BEAM = of("block/bio_lab/beam");
    public static final PartialModel BIO_SUPPORT = of("block/bio_lab/support");
    public static final PartialModel FLAMETHROWER_BODY = of("item/flamethrower_body");
    public static final PartialModel FLAMETHROWER_NEEDLE = of("item/flamethrower_needle");
    public static final PartialModel BIO_JOINT = of("block/bio_lab/joint");
    public static final PartialModel BIO_GRIP = of("block/bio_lab/grip");
    public static final PartialModel BIO_SHAFT = of("block/bio_lab/shaft");
    public static final PartialModel BIO_LIQUID = of("block/bio_lab/liquid");

    private CbcGcPartialModels() {
    }

    /**
     * Принудительно инициализирует класс. Вызывается из конструктора мода - на клиенте, до
     * первой перезагрузки ресурсов. На выделенном сервере не вызывается: {@code PartialModel}
     * существует только на клиенте.
     */
    public static void warmUp() {
        // Оба обращения - существующие статические поля; нужно лишь, чтобы класс инициализировался
        // до ModelEvent.RegisterAdditional.
    }

    private static PartialModel of(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("cbc_gc", path));
    }
}
