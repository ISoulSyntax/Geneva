package net.mcreator.cbcgc.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions;
import rbasamoyai.createbigcannons.index.CBCEntityTypes;
import rbasamoyai.createbigcannons.munitions.GasCloudEntity;
import rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidBlobEffectRegistry;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Боевые отравляющие вещества как снаряды Create: Big Cannons.
 *
 * <h2>Что делает мод</h2>
 * <p>Жидкостный снаряд (fluid shell) — единственный снаряд, который везёт не взрывчатку, а
 * то, что можно распылить. Раньше вещество мода можно было разлить только из ведра, и доставить
 * его к цели было нечем: пушки, стреляющей ипритом по дуге, мод не давал. Теперь вещество
 * заливается в снаряд через Create (рецепт заливки жидкостного снаряда) и разбивается о цель тем
 * же способом, каким это делает зелье у Create.
 *
 * <h2>Два разных исхода, потому что вещества разные</h2>
 * <ul>
 *   <li><b>Прямое попадание в сущность</b> — брызги вещества накрывают цель. Это верно для всех
 *       веществ без исключения, поэтому обработчик ставится каждому. Сила ровно та же, что и у
 *       лужи из ведра: снаряд и так наносит урон взрывом, и удваивать отравление нельзя, иначе
 *       жидкостный снаряд с ипритом бьёт сильнее собственного взрыва.</li>
 *   <li><b>Попадание в блок</b> — и вот тут вещества расходятся по-настоящему.
 *       <ul>
 *         <li>Летучие ({@link #VOLATILE}) заполняют <b>газовое поле мода</b> вокруг точки
 *             попадания. Облако из серной кислоты или из кристалля блю — nonsense: это
 *             нелетучая жидкость или соль, она не может висеть в воздухе.</li>
 *         <li>Нелетучие ({@link #NON_VOLATILE}) оставляют <b>лужи</b>: одна в точке попадания
 *             и ещё 2-4 разбросанных по радиусу разлёта, см. {@link #splash}. Ровно так же
 *             ведёт себя любая жидкость, разлитая с высоты.</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <h2>Почему облако реакции — это чужое сущностное, а не своё</h2>
 * <p>Облако реакции (кислота + отбеливатель и т.п.) берётся целиком у CBC
 * ({@code GasCloudEntity}). Оно уже умеет всё, что нужно: расширяется, сливается с соседним
 * облаком, рисует дым своим цветом, не действует на того, кто в противогазе
 * ({@code isBlockedBy} → {@code GasMaskItem.isWearingWorkingMask}), и не трогает того, кто
 * эффектам не подвержен. Своё облако значило бы писать заново всё то же самое и расходиться
 * с CBC по поведению.
 *
 * <p>Единственное, что приходится решить самому, — каким содержимым наполнить облако.
 * {@code GasCloudEntity} разбирает только {@link PotionContents}, а вещества мода не являются
 * зельями. Поэтому содержимое собирается вручную из эффекта вещества.
 *
 * <h2>Облако снаряда — это газовое поле мода</h2>
 * <p>Раньше попадание летучего вещества в блок спавнило {@code GasCloudEntity} CBC. Теперь
 * снаряд наполняет только {@link CbcGcGasField#emitCloud}: вещество расходится по ячейкам,
 * копится в низинах, распадается, видно газоанализатору и команде {@code /cbc_gc gas}.
 * Мелкие частицы пара рисует обычная система частиц мода, поэтому визуально облако остаётся.
 *
 * <p>{@code GasCloudEntity} теперь спавнится только реакциями жидкостей на земле
 * ({@link #spawnReactionCloud}), для них он и остаётся.
 *
 * <h2>Капель бывает несколько — так задумано, не «чинить»</h2>
 * <p>Выстрел жидкостным снарядом даёт не одно попадание, а несколько: {@code FluidBlobBurst}
 * дробит заряд на отдельные капли (размер капли и есть {@code getBlobSize}, он же радиус
 * разлёта), и каждая летит своей траекторией и попадает своим {@code BlockHitResult}.
 * Обработчик вызывается на каждой из них, поэтому один выстрел наполняет газом несколько
 * сфер — они накладываются и дают одно большое неровное облако, а не ровный круг.
 *
 * <p>Дозы при этом не суммируются: снаряд наносит ровно столько, сколько даёт поле в
 * точке, где стоит цель, — концентрация в ячейке одна, сколько бы капель её ни накрыло.
 *
 * <h2>Про длительность (только облако реакции)</h2>
 * <p>Облако реакции накладывает эффект заново каждую секунду всем, кто в нём стоит, и делит
 * на четыре только эффекты, взятые из зелья ({@code GasCloudEntity#tick} →
 * {@code mapDuration(d -> d / 4)}). Эффекты из {@code customEffects} проходят без деления, а
 * именно туда кладётся вещество, поэтому {@link CbcGcCwaFluids.Agent#duration()} переносится в
 * облако как есть и совпадает с той же величиной, что даёт лужа из ведра. У снаряда этого
 * деления нет вовсе: там работает газовое поле со своим интервалом экспозиции.
 */
public final class CbcGcCbcFluidShells {

    /** id Create: Big Cannons в {@code META-INF/neoforge.mods.toml}. */
    public static final String CBC_MODID = "createbigcannons";

    /**
     * Вещества, которые действительно могут висеть в воздухе. Ключи — как в
     * {@link CbcGcCwaFluids}, температуры кипения приведены для понимания, почему список такой.
     *
     * <ul>
     *   <li>хлор −34 °C, фосген +8 °C, хлорциан +13 °C, цианводород +26 °C — при 20 °C это уже
     *       газ, и в шахте ими душат буквально;</li>
     *   <li>монооксид углерода −192 °C, кислород −183 °C, метан −161 °C — тоже газы, причём
     *       первые два вытесняют кислород, а не жгут;</li>
     *   <li>хлороформ +62 °C — жидкость, но летучая настолько, что опасен именно пар, так что в
     *       виде облака вещество ведёт себя как газ;</li>
     *   <li>иприт +257 °C — единственный нелетучий в списке. Маслянистая жидкость, но
     *       доставляли его именно облаком из снаряда, для этого снаряд и придумали, поэтому
     *       исключение сделано намеренно.</li>
     * </ul>
     *
     * <p>Не попали: серная и надуксусная кислоты, нитроглицерин, кристалль блю, ацетат и нитрат
     * аммония, моющее средство, напалм. Первые двое — нелетучие кислоты, нитроглицерин сгорает и
     * взрывается сам (этим и занят {@code NitroglycerinEffectProcedure}), кристалль блю и соли
     * вообще не растворяются в воздухе, напалм горит, а не дымит.
     */
    private static final Set<String> VOLATILE = Set.of(
        "chlorine",
        "hydrogen_cyanide",
        "carbon_monoxide",
        "phosgene",
        "chlorine_cyanide",
        "oxygen",
        "methane",
        "chloroform",
        "mustard_gas"
    );

    /**
     * Нелетучие вещества: при попадании в блок оставляют лужи на земле, которые можно забрать
     * только ведром. Ключи как в {@link CbcGcCwaFluids}.
     *
     * <p>Это ровно те восемь веществ, которых нет в {@link #VOLATILE}, поэтому список задан явно:
     * он читается глазами и служит проверкой, что две половины не разошлись.
     */
    private static final Set<String> NON_VOLATILE = Set.of(
        "sulfuric_acid",
        "peracetic_acid",
        "nitroglycerin",
        "crystal_blue",
        "ammonium_acetate",
        "ammonium_nitrate",
        "detergent",
        "napalm"
    );

    /** Полсекунды на разлёт облака реакции, до него облако не действует. Как у CBC. */
    private static final int WAIT_TICKS = 10;

    /**
     * Полный заряд жидкостного снаряда в мБ. Именно из него CBC делит заряд на капли
     * (по 500 мБ) и по 125 мБ на блок радиуса, поэтому полный снаряд — 4 блока разлёта.
     */
    private static final int FULL_CHARGE = 2000;

    /** Миллилитров на один оставшийся источник, по аналогии с расчётом капли у CBC. */
    private static final int MB_PER_SOURCE = FULL_CHARGE / 4;

    /** Больше четырёх луж от одного снаряда не разлетается даже вбок. */
    private static final int MAX_SCATTER = 4;

    /**
     * На сколько блоков вниз от точки попадания ищется место под лужу. Брызги в стену стекают
     * по ней, а не висят в воздухе, но и в шахту на 30 блоков падать не могут.
     */
    private static final int MAX_DROP = 8;

    /**
     * Регистрирует вещества в реестре разрывов Create: Big Cannons.
     *
     * <p>Вызывается только после {@code FMLCommonSetupEvent}: раньше реестр жидкостей ещё не
     * наполнен, и {@link BuiltInRegistries#FLUID} отдал бы пустоту на каждый ключ.
     */
    public static void register() {
        int clouds = 0;
        int puddles = 0;
        int direct = 0;
        int missing = 0;

        for (CbcGcCwaFluids.Agent agent : CbcGcCwaFluids.agents()) {
            FlowingFluid fluid = sourceFluid(agent);
            if (fluid == null) {
                missing++;
                CbcGcMod.LOGGER.warn(
                    "Create: Big Cannons: у вещества '{}' нет жидкости в реестре, снаряд с ним будет пустым",
                    agent.agentKey());
                continue;
            }

            direct++;
            FluidBlobEffectRegistry.registerHitEntity(fluid, context -> {
                if (context.level().isClientSide()) {
                    return;
                }
                if (context.result().getEntity() instanceof LivingEntity living) {
                    living.addEffect(dose(agent));
                }
            });

            boolean isVolatile = VOLATILE.contains(agent.agentKey());
            if (isVolatile) {
                clouds++;
                FluidBlobEffectRegistry.registerHitBlock(fluid, context -> {
                    Level level = context.level();
                    if (level.isClientSide()) {
                        return;
                    }
                    BlockPos impact = context.result().getBlockPos();
                    int blobSize = context.burst().getBlobSize();
                    // Снаряд наполняет только газовое поле мода: вещество расходится по
                    // комнате, копится в низинах, распадается и видно газоанализатору.
                    // Облако CBC больше не спавнится — его эффекты и дым заменяет поле,
                    // а мелкие частицы рисует обычная система пара.
                    if (level instanceof ServerLevel serverLevel) {
                        int radius = Math.max(2, blobSize + 1);
                        float amount = Math.min(0.9F, 0.45F + 0.08F * blobSize);
                        CbcGcGasField.emitCloud(serverLevel, impact, agent.agentKey(),
                                amount, radius);
                    }
                });
                continue;
            }
            if (NON_VOLATILE.contains(agent.agentKey())) {
                puddles++;
                FluidBlobEffectRegistry.registerHitBlock(fluid, context -> {
                    Level level = context.level();
                    if (level.isClientSide() || context.fstack().isEmpty()) {
                        return;
                    }
                    splash(level, context.result(), context.burst().getBlobSize(), fluid, context.fstack().amount());
                });
            }
        }

        CbcGcMod.LOGGER.info(
            "Create: Big Cannons: веществ в жидкостном снаряде — {}, из них оставляют облако — {}, лужи — {}",
            direct, clouds, puddles);
        if (missing > 0) {
            CbcGcMod.LOGGER.warn("Create: Big Cannons: {} веществ пропущено из-за отсутствующей жидкости", missing);
        }
    }

    /**
     * Одно касание вещества — ровно то, что наносит лужа из ведра, см.
     * {@link CbcGcCwaFluids}. Экземпляр эффекта мутируемый, поэтому на каждое применение нужен
     * свежий; кэшировать нельзя.
     */
    private static MobEffectInstance dose(CbcGcCwaFluids.Agent agent) {
        return new MobEffectInstance(agent.effect(), agent.duration(), agent.amplifier(), false, true);
    }

    /**
     * Облако, созданное не снарядом, а реакцией жидкостей на земле.
     *
     * <p>Публичный вход для {@code CbcGcInstantReactions}: там нужен только агент по ключу,
     * а не весь разбор снаряда. Класс вызывается только после проверки
     * {@code ModList.isLoaded("createbigcannons")}, поэтому без CBC сюда не попадают.
     */
    public static void spawnReactionCloud(Level level, BlockPos pos, String agentKey, int size,
                                          int duration) {
        CbcGcCwaFluids.Agent agent = CbcGcCwaFluids.agent(agentKey);
        if (agent == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int clamped = Math.max(1, Math.min(size, 16));
        spawnCloud(serverLevel, pos, (byte) clamped, agent, duration);
    }

    private static void spawnCloud(Level level, BlockPos pos, byte blobSize, CbcGcCwaFluids.Agent agent,
                                   int duration) {
        // Цвет облака берётся у эффекта вещества, а не у зелья: у наших эффектов он задан в
        // конструкторе (см. например ChlorineGasPoisonMobEffect) и совпадает с цветом частиц
        // отравления, так что облако выглядит как то же вещество, а не как зелье.
        int color = agent.effect().value().getColor();

        GasCloudEntity cloud = CBCEntityTypes.GAS_CLOUD.create(level);
        cloud.setPos(Vec3.atCenterOf(pos));
        cloud.setWaitTime(WAIT_TICKS);
        // Размер задаётся размером капли снаряда, а не константой: CBC считает его из заряда
        // (500 мБ на каплю и 125 мБ на блок радиуса), поэтому облако тем больше, чем плотнее
        // заряжен снаряд. Полностью заряженный снаряд даёт 4 капли радиусом 4 блока.
        cloud.setSize(blobSize);
        cloud.setDuration(duration);
        // Порядок важен: setPotionContents перекрашивает облако цветом содержимого, если цвет ещё
        // не зафиксирован, поэтому фиксированный цвет ставится вторым.
        cloud.setPotionContents(new PotionContents(Optional.empty(), Optional.of(color),
            List.of(dose(agent))));
        cloud.setFixedColor(color);
        level.addFreshEntity(cloud);
    }

    /**
     * Исходная (не текущая) жидкость вещества по ключу из {@link CbcGcCwaFluids}, либо
     * {@code null}, если её нет в реестре.
     *
     * <p>Брать нужно исходную, а не текущую: у текущей свой id с префиксом {@code flowing_}, а
     * снаряд заливается именно исходной — так же, как лужа из ведра ставит {@code flowing_} в
     * соседние блоки уже сама.
     *
     * <p>Возвращается именно {@link FlowingFluid}, а не {@code Fluid}: {@code getSource(boolean)}
     * есть только у текучей жидкости, а {@code Fluids.EMPTY} текучей не является — проверка
     * {@code instanceof} заодно отсекает и его, без отдельной ветки.
     */
    private static FlowingFluid sourceFluid(CbcGcCwaFluids.Agent agent) {
        Fluid fluid = BuiltInRegistries.FLUID.get(
            ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, agent.agentKey()));
        return fluid instanceof FlowingFluid flowing ? flowing : null;
    }

    /**
     * Разливает нелетучее вещество лужами: одна обязательно в точке попадания, остальные
     * случайно разбрасываются по радиусу разлёта.
     *
     * <p>Лужа ставится тем же блоком, что и лужа из ведра ({@code CbcGcAgentBlock}), а не
     * отдельным «персистентным» блоком: иначе одна и та же жидкость жила бы в мире сразу под
     * двумя разными правилами — разлитая из ведра горела бы, а оставшаяся после снаряда ещё
     * и выкапывалась бы. Заодно снимается вопрос, чем лужи отличаются друг от друга.
     *
     * <p>Радиус разлёта берётся у снаряда, а не задаётся константой: {@code getBlobSize} у CBC
     * считается из заряда, поэтому полупустой снаряд разбрызгает вещество теснее полного.
     */
    private static void splash(Level level, BlockHitResult hit, int blobSize, FlowingFluid fluid, int amount) {
        RandomSource random = level.getRandom();
        int radius = Math.max(1, blobSize);

        // Точка попадания. Блок, в который попали, занят, поэтому лужа встаёт перед ним —
        // по той грани, о которую ударил снаряд, — и, если там тесно, стекает вниз.
        pour(level, hit.getBlockPos().relative(hit.getDirection()), fluid, MAX_DROP);

        // Сколько источников вообще выдерживает заряд: по 500 мБ на источник. Полный заряд
        // 2000 мБ даёт все четыре, а недозаряженный снаряд оставляет лужу в точке попадания
        // и одну вместо щедрого разброса полным зарядом.
        int budget = Math.min(MAX_SCATTER, amount / MB_PER_SOURCE);
        int scatter = Math.min(2 + random.nextInt(3), budget);

        Set<BlockPos> poured = new HashSet<>();
        // Попыток больше, чем луж, потому что часть точек отбрасывается: за пределами
        // радиуса, занята твёрдым блоком или совпала с уже разлитой.
        for (int attempt = 0; attempt < scatter * 4 && poured.size() < scatter; attempt++) {
            int dx = offset(random, radius);
            int dy = offset(random, radius);
            int dz = offset(random, radius);
            if (dx * dx + dy * dy + dz * dz > radius * radius) {
                continue;
            }
            BlockPos target = hit.getBlockPos().offset(dx, dy, dz);
            if (poured.add(target)) {
                pour(level, target, fluid, MAX_DROP);
            }
        }
    }

    /**
     * Ставит источник жидкости в ближайший подходящий блок, начиная с {@code from} и уходя
     * вниз: брызги в стену стекают по ней, а не висят в воздухе.
     *
     * <p>Воздух подходит по {@code canBeReplaced} сам по себе — у него этот флаг стоит по
     * умолчанию, — поэтому отдельно проверять {@code isAir()} не нужно.
     *
     * @param maxDrop сколько блоков вниз искать место, прежде чем сдаться
     * @return {@code true}, если лужа появилась
     */
    private static boolean pour(Level level, BlockPos from, FlowingFluid fluid, int maxDrop) {
        BlockState source = fluid.getSource(false).createLegacyBlock();
        BlockPos pos = from;
        for (int i = 0; i <= maxDrop && pos.getY() > level.getMinBuildHeight(); i++, pos = pos.below()) {
            if (level.getBlockState(pos).canBeReplaced(fluid)) {
                // setBlockAndUpdate, а не setBlock: обновление соседей нужно, чтобы жидкость
                // пошла дальше и улеглась, а не осталась висеть источником в стене
                level.setBlockAndUpdate(pos, source);
                // Напалм из снаряда обязан горить сразу: он и разбрызгивается раскалённым,
                // иначе бомба с напалмом требовала бы отдельной спички, которую ещё и надо
                // успеть донести до разлива. Остальные вещества здесь просто игнорируются.
                if (level instanceof ServerLevel serverLevel) {
                    CbcGcIgnitionReactions.igniteIfSelfIgniting(serverLevel, pos);
                }
                return true;
            }
        }
        return false;
    }

    /** Случайное смещение в диапазоне от {@code -radius} до {@code +radius} включительно. */
    private static int offset(RandomSource random, int radius) {
        return random.nextInt(2 * radius + 1) - radius;
    }

    private CbcGcCbcFluidShells() {
    }
}
