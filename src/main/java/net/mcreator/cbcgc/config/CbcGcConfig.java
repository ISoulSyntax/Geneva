package net.mcreator.cbcgc.config;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.util.Locale;

/**
 * Сила взрывов нитроглицерина и ацетонпероксида.
 *
 * <p>Раньше эти числа жили в четырёх разных файлах: облитый нитроглицерин взрывался
 * силой 7.0 в {@code CbcGcCwaFluids}, бегущий облитый — теми же 7.0 в
 * {@code NitroglycerinEffectProcedure}, облитый ацетонпероксид — 6.0 в
 * {@code AcetonePeroxideMobEffect}, а лужи обоих — 3.5 и 2.0 в
 * {@code CbcGcIgnitionReactions}. Четыре числа, потому что это четыре разных события:
 * на человеке вещества примерно вдвое больше, чем в одном блоке лужи, и путать их
 * нельзя. Сами значения остались прежними — здесь только одно место, где их крутить.
 *
 * <p>Почему числа именно такие, а не другие:
 *
 * <ul>
 *   <li><b>Нитроглицерин, облитый (7.0).</b> Человек в нём купался целиком, и на нём
 *       вещества в разы больше, чем в блоке лужи: 7.0 против 3.5, то есть вдвое.
 *       Разница не украшение — бегущий промокший должен рваться сильнее, чем пролитая
 *       лужа под ногами.</li>
 *   <li><b>Нитроглицерин, лужа (3.5).</b> В одном блоке примерно в четыре раза меньше
 *       вещества, чем на человеке, который в нём купался. Взрывов при этом столько,
 *       сколько блоков в луже, так что большая лужа в сумме бьёт очень сильно — и это
 *       правда верно: разлитый нитроглицерин действительно сносит всё на своём пути.</li>
 *   <li><b>Ацетонпероксид, облитый (6.0).</b> Единственное, что здесь нельзя менять
 *       вслепую: TATP — первичное взрывчатое, его сила в чувствительности, а не в
 *       мощности. Стоить наравне с TNT (4.0) он не должен: игрок быстро понял бы, что
 *       TNT не нужен.</li>
 *   <li><b>Ацетонпероксид, лужа (2.0).</b> Меньше четвёрки, то есть меньше ванильного
 *       TNT, и это единственное верное соотношение: настоящий триацетонтрипероксид не
 *       разрушает ничего. Он не бризантное вещество, а инициатор, и вся его сила в том,
 *       что он срабатывает от чего угодно. Взрыв 500 граммов — это вспышка и ударная
 *       волна в ушах, а не воронка в стене. Играть это должно не слабостью, а тем, что
 *       лужу нельзя обойти: у нитроглицерина преимущество в дистанции, у ацетонпероксида
 *       — в том, что дистанции нет.</li>
 * </ul>
 *
 * <p>Сохраняется в {@code config/cbc_gc-common.toml}, читается в момент взрыва, то есть
 * правка в файле применяется без перезапуска сервера, достаточно перезайти в мир.
 */
public final class CbcGcConfig {

    /** Облитый нитроглицерин: человек, на котором он есть, взрывается с этой силой. */
    public static final double NITROGLYCERIN_SOAKED_DEFAULT = 7.0D;

    /** Лужа нитроглицерина: мощность подрыва одного блока вещества. */
    public static final double NITROGLYCERIN_PUDDLE_DEFAULT = 3.5D;

    /** Облитый ацетонпероксид. */
    public static final double ACETONE_PEROXIDE_SOAKED_DEFAULT = 6.0D;

    /** Лужа ацетонпероксида: меньше ванильного TNT, и это принципиально. */
    public static final double ACETONE_PEROXIDE_PUDDLE_DEFAULT = 2.0D;

    /**
     * Верхняя граница шкалы.
     *
     * <p>64.0 — это примерно стена из бедрока вокруг места подрыва, то есть предел, за
     * которым взрыв уже не помещается в читаемый игровой смысл. Кто захочет сильнее —
     * захочет мод на разрушение мира, а не на химию.
     */
    private static final double MAX_POWER = 64.0D;

    private static final ModConfigSpec SPEC;

    private static final ModConfigSpec.ConfigValue<Double> NITROGLYCERIN_SOAKED;
    private static final ModConfigSpec.ConfigValue<Double> NITROGLYCERIN_PUDDLE;
    private static final ModConfigSpec.ConfigValue<Double> ACETONE_PEROXIDE_SOAKED;
    private static final ModConfigSpec.ConfigValue<Double> ACETONE_PEROXIDE_PUDDLE;

    // --- Gas field ---------------------------------------------------------------------
    private static final ModConfigSpec.BooleanValue GAS_ENABLED;
    private static final ModConfigSpec.IntValue GAS_UPDATE_INTERVAL;
    private static final ModConfigSpec.IntValue GAS_CELL_SIZE;
    private static final ModConfigSpec.DoubleValue GAS_DIFFUSION;
    private static final ModConfigSpec.DoubleValue GAS_SPREAD_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue GAS_DECAY_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue GAS_BUOYANCY;
    private static final ModConfigSpec.DoubleValue GAS_EMISSION_PUDDLE;
    private static final ModConfigSpec.DoubleValue GAS_EMISSION_MACHINE;
    private static final ModConfigSpec.IntValue GAS_ACTIVE_RADIUS;
    private static final ModConfigSpec.IntValue GAS_MAX_ACTIVE_CELLS;
    private static final ModConfigSpec.IntValue GAS_EXPOSURE_INTERVAL;
    private static final ModConfigSpec.IntValue GAS_PARTICLE_INTERVAL;
    private static final ModConfigSpec.IntValue GAS_PARTICLE_REACH;
    private static final ModConfigSpec.DoubleValue GAS_PARTICLE_DENSITY;
    private static final ModConfigSpec.DoubleValue GAS_EXPOSURE_THRESHOLD;
    private static final ModConfigSpec.DoubleValue GAS_PARTICLE_THRESHOLD;
    private static final ModConfigSpec.DoubleValue GAS_DEBUG_THRESHOLD;
    private static final ModConfigSpec.IntValue GAS_MAX_AGENTS_PER_CELL;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("explosions");

        builder.push("nitroglycerin");
        NITROGLYCERIN_SOAKED = builder.defineInRange(
            "soaked", NITROGLYCERIN_SOAKED_DEFAULT, 0.0D, MAX_POWER, Double.class);
        NITROGLYCERIN_PUDDLE = builder.defineInRange(
            "puddle", NITROGLYCERIN_PUDDLE_DEFAULT, 0.0D, MAX_POWER, Double.class);
        builder.pop();

        builder.push("acetone_peroxide");
        ACETONE_PEROXIDE_SOAKED = builder.defineInRange(
            "soaked", ACETONE_PEROXIDE_SOAKED_DEFAULT, 0.0D, MAX_POWER, Double.class);
        ACETONE_PEROXIDE_PUDDLE = builder.defineInRange(
            "puddle", ACETONE_PEROXIDE_PUDDLE_DEFAULT, 0.0D, MAX_POWER, Double.class);
        builder.pop();

        builder.pop();

        // Gas field: sparse concentration cells instead of a per-player block scan.
        builder.push("gas_field");
        builder.comment(
            "Sparse gas simulation. enabled=false returns to the legacy model (a one-block",
            "vapour layer above each source, sampled by a line-of-sight ray).");

        GAS_ENABLED = builder.comment(
            "Master switch for the gas field.",
            "true  - gas spreads, accumulates and decays in 3D cells;",
            "false - legacy per-source vapour; cheaper on tiny servers, less realistic.")
            .define("enabled", true);

        GAS_UPDATE_INTERVAL = builder.comment(
            "Ticks between diffusion and decay updates. THE MAIN PERFORMANCE KNOB.",
            "5  = 4 updates/second (default, smooth smoke);",
            "10 = 2 updates/second (about half the CPU);",
            "20 = 1 update/second (slow but very cheap);",
            "1  = every tick (expensive, only for small servers).")
            .defineInRange("updateIntervalTicks", 5, 1, 100);

        GAS_CELL_SIZE = builder.comment(
            "Side of one gas cell in blocks.",
            "1 = exact block boundaries (default): gas cannot pass through a stone wall;",
            "2 or 4 = cheaper, but a wall inside a cell may leak because the whole cell",
            "is treated as one volume. Use larger values only if you accept that.")
            .defineInRange("cellSize", 1, 1, 8);

        GAS_DIFFUSION = builder.comment(
            "Fraction of a cell's gas that spreads to its six neighbours per update.",
            "0.0 disables spreading; 0.35 is a visible cloud; above 0.5 may look unstable.")
            .defineInRange("diffusion", 0.35D, 0.0D, 0.5D);

        GAS_SPREAD_MULTIPLIER = builder.comment(
            "Global multiplier for per-substance spread distance.",
            "1.0 = the tuned defaults (+2..4 blocks compared with the old field);",
            "0.7 = shorter clouds, 1.5 = noticeably longer clouds.",
            "This multiplies the per-agent factor from CbcGcGasMath.spreadMultiplier.")
            .defineInRange("spreadMultiplier", 1.0D, 0.5D, 2.0D);

        GAS_DECAY_MULTIPLIER = builder.comment(
            "Multiplier for each gas's half-life.",
            "1.0 = defaults; 2.0 = gas stays twice as long; 0.5 = dissipates twice as fast.")
            .defineInRange("decayMultiplier", 1.0D, 0.1D, 10.0D);

        GAS_BUOYANCY = builder.comment(
            "How strongly light gases rise and heavy gases sink.",
            "0.0 = purely symmetric diffusion; 0.25 = default; 1.0 = strong layering.")
            .defineInRange("buoyancy", 0.25D, 0.0D, 1.0D);

        GAS_EMISSION_PUDDLE = builder.comment(
            "Concentration added per second by one fluid source block.",
            "A 10-block puddle therefore adds 10x this value per second.")
            .defineInRange("emissionPerSourcePerSecond", 0.4D, 0.0D, 10.0D);

        GAS_EMISSION_MACHINE = builder.comment(
            "Concentration added per second by one running aluminium mixer.")
            .defineInRange("emissionPerMachinePerSecond", 0.5D, 0.0D, 10.0D);

        GAS_ACTIVE_RADIUS = builder.comment(
            "Only chunks within this many chunks of a player are simulated.",
            "4 = 64 blocks around each player; larger values cost more and keep gas longer.")
            .defineInRange("activeRadiusChunks", 4, 1, 16);

        GAS_MAX_ACTIVE_CELLS = builder.comment(
            "Hard budget: at most this many non-empty cells are diffused per level per update.",
            "Nearby chunks are processed first when the budget is exceeded.")
            .defineInRange("maxActiveCellsPerLevel", 8192, 256, 65536);

        GAS_EXPOSURE_INTERVAL = builder.comment(
            "Ticks between exposure checks for entities. Does not affect diffusion.",
            "10 = twice per second; larger values make damage ticks rarer.")
            .defineInRange("exposureIntervalTicks", 10, 1, 100);

        GAS_PARTICLE_INTERVAL = builder.comment(
            "Ticks between client particle emissions. Purely visual; no gameplay effect.")
            .defineInRange("particleIntervalTicks", 10, 1, 100);

        GAS_PARTICLE_REACH = builder.comment(
            "Visual packet radius only; does not expand gas simulation or load chunks.",
            "Client fog quality applies its own distance and particle limits.")
            .defineInRange("particleReachBlocks", 128, 4, 128);

        GAS_PARTICLE_DENSITY = builder.comment(
            "Multiplier for the number of particles per cell. 0 disables particles.")
            .defineInRange("particleDensity", 1.0D, 0.0D, 5.0D);

        GAS_EXPOSURE_THRESHOLD = builder.comment(
            "Minimum concentration before an entity is affected.",
            "Lower = weak wisps hurt; higher = only thick clouds hurt.")
            .defineInRange("exposureThreshold", 0.03D, 0.0D, 1.0D);

        GAS_PARTICLE_THRESHOLD = builder.comment(
            "Minimum concentration before a cell emits visible smoke.")
            .defineInRange("particleThreshold", 0.02D, 0.0D, 1.0D);

        GAS_DEBUG_THRESHOLD = builder.comment(
            "Minimum concentration at which gas cells are drawn as translucent boxes.",
            "Raise it to see only dense gas; lower it to inspect faint diffusion tails.")
            .defineInRange("debugThreshold", 0.05D, 0.0D, 1.0D);

        GAS_MAX_AGENTS_PER_CELL = builder.comment(
            "Maximum distinct substances tracked in one cell. Extra substances are ignored.")
            .defineInRange("maxAgentsPerCell", 3, 1, 8);

        builder.pop();

        SPEC = builder.build();
    }

    private CbcGcConfig() {
    }

    /**
     * Регистрирует файл конфига.
     *
     * <p>COMMON, а не SERVER: SERVER живёт в {@code world/serverconfig} и перечитывается
     * только вместе с миром, то есть крутить силу взрыва пришлось бы заново для каждого
     * сохранения. COMMON лежит в одном {@code config/cbc_gc-common.toml} и касается
     * только серверной половины игры — значения читаются в момент вызова
     * {@code level.explode}, клиенту они не нужны вовсе.
     */
    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    // --- Runtime gas tuning ------------------------------------------------------------

    /**
     * Описание одной газовой настройки для команды {@code /cbc_gc gas config}.
     *
     * @param key         имя без пути {@code gas_field.}
     * @param value       текущее значение
     * @param bounds      допустимый диапазон либо {@code true|false}
     * @param description что ключ делает и на что влияет
     */
    public record GasEntry(String key, String value, String bounds, String description) {
    }

    /** Все газовые настройки с текущими значениями — для команды и подсказок. */
    public static List<GasEntry> gasEntries() {
        return List.of(
            entry("enabled", GAS_ENABLED,
                "главный выключатель газового поля; false — старый пар над лужей, самый дешёвый режим"),
            entry("cellSize", GAS_CELL_SIZE,
                "сторона ячейки в блоках; больше — дешевле, но стена внутри ячейки газ не держит; смена стирает поле"),
            entry("updateIntervalTicks", GAS_UPDATE_INTERVAL,
                "тиков между обновлениями диффузии и распада — главный регулятор нагрузки"),
            entry("diffusion", GAS_DIFFUSION,
                "доля газа, уходящая в шесть соседей за обновление; 0 — не растекается, выше 0.5 — нестабильно"),
            entry("spreadMultiplier", GAS_SPREAD_MULTIPLIER,
                "общий множитель дальности растекания для всех веществ"),
            entry("decayMultiplier", GAS_DECAY_MULTIPLIER,
                "множитель времени полураспада: больше — газ живёт дольше"),
            entry("buoyancy", GAS_BUOYANCY,
                "насколько сильнее тяжёлые газы идут вниз, а лёгкие вверх"),
            entry("emissionPuddlePerSecond", GAS_EMISSION_PUDDLE,
                "сколько газа выделяет одна лужа за секунду"),
            entry("emissionMachinePerSecond", GAS_EMISSION_MACHINE,
                "сколько газа выделяет открытая машина (миксер) за секунду"),
            entry("activeRadiusChunks", GAS_ACTIVE_RADIUS,
                "радиус активных чанков вокруг игроков; дальше газ не обновляется и не растекается"),
            entry("maxActiveCellsPerLevel", GAS_MAX_ACTIVE_CELLS,
                "жёсткий бюджет ячеек за один проход диффузии на измерение"),
            entry("exposureIntervalTicks", GAS_EXPOSURE_INTERVAL,
                "как часто газ наносит дозу сущностям"),
            entry("particleIntervalTicks", GAS_PARTICLE_INTERVAL,
                "как часто спавнятся частицы дыма"),
            entry("particleReachBlocks", GAS_PARTICLE_REACH,
                "радиус, в котором рисуются частицы газа"),
            entry("particleDensity", GAS_PARTICLE_DENSITY,
                "плотность частиц на одну ячейку"),
            entry("exposureThreshold", GAS_EXPOSURE_THRESHOLD,
                "минимальная концентрация, при которой газ действует на сущность"),
            entry("particleThreshold", GAS_PARTICLE_THRESHOLD,
                "минимальная концентрация для дыма и показаний газоанализатора"),
            entry("debugThreshold", GAS_DEBUG_THRESHOLD,
                "минимальная концентрация, при которой рисуются полупрозрачные кубы газа"),
            entry("maxAgentsPerCell", GAS_MAX_AGENTS_PER_CELL,
                "сколько разных веществ помещается в одну ячейку; лишние игнорируются")
        );
    }

    /** Текущее значение по ключу либо {@code null}, если ключа нет. */
    public static String gasValue(String key) {
        for (GasEntry entry : gasEntries()) {
            if (entry.key().equals(key)) {
                return entry.value();
            }
        }
        return null;
    }

    /**
     * Меняет газовую настройку на лету и сразу пишет её в {@code cbc_gc-common.toml}.
     *
     * <p>Значение обрезается по диапазону из {@link ModConfigSpec.ValueSpec}: вписать
     * {@code updateIntervalTicks=1000} нельзя, оно станет 100. Ошибки не бросаются —
     * команда показывает текст, поэтому возвращается строка.
     *
     * @return {@code null}, если применили; иначе текст ошибки
     */
    public static String setGas(String key, String raw) {
        if (key == null || raw == null) {
            return "нужны ключ и значение";
        }
        try {
            switch (key) {
                case "enabled" -> apply(GAS_ENABLED, parseBool(raw));
                case "cellSize" -> apply(GAS_CELL_SIZE, clampInt(GAS_CELL_SIZE, raw));
                case "updateIntervalTicks" ->
                        apply(GAS_UPDATE_INTERVAL, clampInt(GAS_UPDATE_INTERVAL, raw));
                case "diffusion" -> apply(GAS_DIFFUSION, clampDouble(GAS_DIFFUSION, raw));
                case "spreadMultiplier" ->
                        apply(GAS_SPREAD_MULTIPLIER, clampDouble(GAS_SPREAD_MULTIPLIER, raw));
                case "decayMultiplier" ->
                        apply(GAS_DECAY_MULTIPLIER, clampDouble(GAS_DECAY_MULTIPLIER, raw));
                case "buoyancy" -> apply(GAS_BUOYANCY, clampDouble(GAS_BUOYANCY, raw));
                case "emissionPuddlePerSecond" ->
                        apply(GAS_EMISSION_PUDDLE, clampDouble(GAS_EMISSION_PUDDLE, raw));
                case "emissionMachinePerSecond" ->
                        apply(GAS_EMISSION_MACHINE, clampDouble(GAS_EMISSION_MACHINE, raw));
                case "activeRadiusChunks" ->
                        apply(GAS_ACTIVE_RADIUS, clampInt(GAS_ACTIVE_RADIUS, raw));
                case "maxActiveCellsPerLevel" ->
                        apply(GAS_MAX_ACTIVE_CELLS, clampInt(GAS_MAX_ACTIVE_CELLS, raw));
                case "exposureIntervalTicks" ->
                        apply(GAS_EXPOSURE_INTERVAL, clampInt(GAS_EXPOSURE_INTERVAL, raw));
                case "particleIntervalTicks" ->
                        apply(GAS_PARTICLE_INTERVAL, clampInt(GAS_PARTICLE_INTERVAL, raw));
                case "particleReachBlocks" ->
                        apply(GAS_PARTICLE_REACH, clampInt(GAS_PARTICLE_REACH, raw));
                case "particleDensity" ->
                        apply(GAS_PARTICLE_DENSITY, clampDouble(GAS_PARTICLE_DENSITY, raw));
                case "exposureThreshold" ->
                        apply(GAS_EXPOSURE_THRESHOLD, clampDouble(GAS_EXPOSURE_THRESHOLD, raw));
                case "particleThreshold" ->
                        apply(GAS_PARTICLE_THRESHOLD, clampDouble(GAS_PARTICLE_THRESHOLD, raw));
                case "debugThreshold" ->
                        apply(GAS_DEBUG_THRESHOLD, clampDouble(GAS_DEBUG_THRESHOLD, raw));
                case "maxAgentsPerCell" ->
                        apply(GAS_MAX_AGENTS_PER_CELL, clampInt(GAS_MAX_AGENTS_PER_CELL, raw));
                default -> {
                    return "неизвестный ключ: " + key;
                }
            }
        } catch (NumberFormatException exception) {
            return "нужно число: " + raw;
        }
        return null;
    }

    private static GasEntry entry(String key, ModConfigSpec.ConfigValue<?> value,
                                  String description) {
        ModConfigSpec.Range<?> range = value.getSpec().getRange();
        String bounds = range == null
                ? "true|false"
                : range.getMin() + ".." + range.getMax();
        return new GasEntry(key, String.valueOf(value.get()), bounds, description);
    }

    private static <T> void apply(ModConfigSpec.ConfigValue<T> value, T next) {
        value.set(next);
        value.save();
    }

    private static int clampInt(ModConfigSpec.IntValue value, String raw) {
        Object corrected = value.getSpec().correct(Integer.parseInt(raw.trim()));
        return corrected instanceof Number number ? number.intValue() : 0;
    }

    private static double clampDouble(ModConfigSpec.DoubleValue value, String raw) {
        Object corrected = value.getSpec().correct(Double.parseDouble(raw.trim()));
        return corrected instanceof Number number ? number.doubleValue() : 0.0D;
    }

    private static boolean parseBool(String raw) {
        String text = raw.trim().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "true", "on", "1", "yes" -> true;
            case "false", "off", "0", "no" -> false;
            default -> throw new NumberFormatException(text);
        };
    }

    /** @see #NITROGLYCERIN_SOAKED_DEFAULT */
    public static float nitroglycerinSoakedPower() {
        return NITROGLYCERIN_SOAKED.get().floatValue();
    }

    /** @see #NITROGLYCERIN_PUDDLE_DEFAULT */
    public static float nitroglycerinPuddlePower() {
        return NITROGLYCERIN_PUDDLE.get().floatValue();
    }

    /** @see #ACETONE_PEROXIDE_SOAKED_DEFAULT */
    public static float acetonePeroxideSoakedPower() {
        return ACETONE_PEROXIDE_SOAKED.get().floatValue();
    }

    /** @see #ACETONE_PEROXIDE_PUDDLE_DEFAULT */
    public static float acetonePeroxidePuddlePower() {
        return ACETONE_PEROXIDE_PUDDLE.get().floatValue();
    }

    // --- Gas field getters -------------------------------------------------------------

    public static boolean gasFieldEnabled() {
        return GAS_ENABLED.get();
    }

    public static int gasUpdateIntervalTicks() {
        return GAS_UPDATE_INTERVAL.get();
    }

    public static int gasCellSize() {
        return GAS_CELL_SIZE.get();
    }

    public static float gasDiffusion() {
        return GAS_DIFFUSION.get().floatValue();
    }

    public static float gasSpreadMultiplier() {
        return GAS_SPREAD_MULTIPLIER.get().floatValue();
    }

    public static float gasDecayMultiplier() {
        return GAS_DECAY_MULTIPLIER.get().floatValue();
    }

    public static float gasBuoyancy() {
        return GAS_BUOYANCY.get().floatValue();
    }

    public static float gasEmissionPerSourcePerSecond() {
        return GAS_EMISSION_PUDDLE.get().floatValue();
    }

    public static float gasEmissionPerMachinePerSecond() {
        return GAS_EMISSION_MACHINE.get().floatValue();
    }

    public static int gasActiveRadiusChunks() {
        return GAS_ACTIVE_RADIUS.get();
    }

    public static int gasMaxActiveCellsPerLevel() {
        return GAS_MAX_ACTIVE_CELLS.get();
    }

    public static int gasExposureIntervalTicks() {
        return GAS_EXPOSURE_INTERVAL.get();
    }

    public static int gasParticleIntervalTicks() {
        return GAS_PARTICLE_INTERVAL.get();
    }

    public static int gasParticleReachBlocks() {
        return GAS_PARTICLE_REACH.get();
    }

    public static float gasParticleDensity() {
        return GAS_PARTICLE_DENSITY.get().floatValue();
    }

    public static float gasExposureThreshold() {
        return GAS_EXPOSURE_THRESHOLD.get().floatValue();
    }

    public static float gasParticleThreshold() {
        return GAS_PARTICLE_THRESHOLD.get().floatValue();
    }

    public static float gasDebugThreshold() {
        return GAS_DEBUG_THRESHOLD.get().floatValue();
    }

    public static int gasMaxAgentsPerCell() {
        return GAS_MAX_AGENTS_PER_CELL.get();
    }
}
