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

    /** Новая лаборатория. Координаты тайлов соответствуют генератору bio_lab_tiles.json. */
    public record LabTile(int x, int y, int z, PartialModel model) { }
    public static final LabTile[] BIO_COMPACT = labTiles("compact", new int[][]{
            {0,0,0},{0,1,0}});
    public static final LabTile[] BIO_WIDE = labTiles("wide", new int[][]{
            {-1,0,-2},{-1,0,-1},{-1,0,0},{0,0,-2},{0,0,-1},{0,0,0},
            {1,0,-2},{1,0,-1},{1,0,0},{0,1,-1}});
    public static final PartialModel BIO_BEAM = of("block/bio_lab/beam");
    public static final PartialModel BIO_SUPPORT = of("block/bio_lab/support");
    public static final PartialModel FLAMETHROWER_BODY = of("item/flamethrower_body");
    public static final PartialModel FLAMETHROWER_NEEDLE = of("item/flamethrower_needle");
    public static final PartialModel BIO_JOINT = of("block/bio_lab/joint");
    public static final PartialModel BIO_GRIP = of("block/bio_lab/grip");
    public static final PartialModel BIO_SHAFT = of("block/bio_lab/shaft");
    public static final PartialModel BIO_LIQUID = of("block/bio_lab/liquid");

    private static LabTile[] labTiles(String name, int[][] positions) {
        LabTile[] tiles = new LabTile[positions.length];
        for (int i=0; i<positions.length; i++) {
            int[] p = positions[i];
            tiles[i] = new LabTile(p[0],p[1],p[2],of("block/bio_lab/"+name+"_"+p[0]+"_"+p[1]+"_"+p[2]));
        }
        return tiles;
    }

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
