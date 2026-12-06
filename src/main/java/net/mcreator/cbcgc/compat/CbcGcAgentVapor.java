package net.mcreator.cbcgc.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.create.AluminumMixerBlockEntity;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.particle.CbcGcVaporParticleOptions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Пар над веществом: производство каждого агента должно быть вредным, поэтому воздух над
 * лужей, чашей и работающим миксером наполняется этим веществом.
 *
 * <h2>Помещение запирается стенами и крышей</h2>
 * <p>Пар ставится только над блоком, у которого сверху воздух: в открытом поле он рассеивается
 * в первую же проверку, а в закрытой комнате копится. Решается это не запретом на ходьбу,
 * а тем, что доза идёт лучом: сквозь стену луч не проходит, поэтому в отделённой комнате без
 * маски действительно нечем дышать, а на улице чисто.
 *
 * <h2>Почему своя механика, а не облако Create: Big Cannons</h2>
 * <p>Облако CBC для этого не годится, и это видно прямо в байт-коде
 * {@code SmokeEmitterEntity#tick}: оно берёт {@code getEntitiesOfClass} по кубе
 * {@code getBoundingBox().inflate(d)} и накладывает эффект всем подряд. Проверки блоков,
 * трассировки луча и {@code blocksBetween} в классе нет вовсе - единственный вызов
 * {@code blockPosition()} относится к {@code canChunkLoad()}, то есть отвечает на вопрос
 * «загружен ли чанк», а не «есть ли стена». Значит пар из запертой комнаты выходил бы
 * наружу и отравлял бы двор, а «производить в отдельной комнате» было бы невозможно.
 *
 * <p>Дыма это тоже не лечит: в {@code GasCloudEntity#getParticle()} масштаб частицы зашит
 * константой {@code 2.0f} и от размера облака не зависит, а прозрачность задать нечем вовсе.
 * Поэтому дым теперь наш собственный, см. {@link CbcGcVaporParticle}, а у CBC остаётся только
 * противогаз.
 *
 * <h2>Дымит не всё подряд</h2>
 * <p>Дым есть только у тех веществ, у которых в реестре заполнено
 * {@link CbcGcCwaFluids.VaporShape}. Напалм, нитроглицерин и ацетонпероксид её не имеют
 * намеренно: первые два - масла, третье - кристаллы, и ни одно из них не испаряется в
 * воздух. Отдельного списка дымящих здесь нет и быть не должно: он разъехался бы с
 * реестром веществ, и вещество начало бы дымить вопреки себе.
 *
 * <p>Доза от картинки отделена: доза работает в радиусе {@link CbcGcCwaFluids#DOSE_REACH}, дым виден в
 * {@link #VISUAL_REACH}, и ни то ни другое не требует, чтобы рядом кто-то стоял.
 *
 * <h2>Доза идёт тем же входом, что и касание</h2>
 * <p>Оба попадания - под ноги и по воздуху - заканчиваются в {@link CbcGcCwaFluids#apply} и
 * различаются только {@link CbcGcCwaFluids.Exposure}, из которого читается защита. Пар когда-то
 * накладывал эффект своим собственным вызовом, и это стоило двух молчаливых расхождений: у
 * дымящегося напалма не было второго состояния, и таймер обновлялся в обход порога продления.
 * Разводить поведение - можно и нужно, разводить точку входа - нельзя.
 *
 * @see CbcGcCwaFluids#checkEntity то же самое, но от жидкости под ногами, а не по воздуху
 */
@EventBusSubscriber
public final class CbcGcAgentVapor {

    // Радиус дозы живёт в CbcGcCwaFluids#DOSE_REACH: на него ссылается и контактный путь,
    // и свои два числа с одним смыслом разъехались бы при первой же правке. Обход ниже
    // обтянут не им, а MAX_DOSE_REACH - самым дальним веществом, иначе CO с его
    // 9.3 блоками не дотягивался бы дальше старых четырёх и не отличался бы от хлора.

    /** Тиков между обходами дозы: доза обновляется каждые полсекунды, чаще незачем. */
    public static final int SCAN_PERIOD = 10;

    /**
     * На сколько блоков от игрока виден пар.
     *
     * <p>Раньше дым жил ровно там же, где раздавалась доза, то есть в радиусе
     * {@link CbcGcCwaFluids#MAX_DOSE_REACH}, и стоило отойти на пять блоков, как лужа переставала дымить вовсе.
     * Картинка и лечение - разные вещи: лужу должно быть видно издалека, даже если никого
     * рядом нет, а доза при этом никого не касается.
     *
     * <p>Потолок - не наш: {@code LevelRenderer#addParticleInternal} отбрасывает частицы
     * дальше 32 блоков от камеры ({@code distanceToSqr > 1024.0D}), так что просить больше
     * бессмысленно, частицы просто не появятся.
     */
    private static final double VISUAL_REACH = 20.0D;

    /**
     * Тиков между обходами дыма.
     *
     * <p>Вдвое реже, чем доза. Куб радиусом 20 — это около 69 тысяч позиций, но обходятся
     * не все блоки: секция 16x16x16 пропускается целиком, если в её палитре нет ни нашего
     * вещества, ни блока с сущностью (см. {@link #forEachCandidate}). В обычном мире таких
     * секций подавляющее большинство, поэтому на игрока остаются сотни проверок, а не
     * десятки тысяч.
     */
    private static final int VISUAL_SCAN_PERIOD = 20;

    /**
     * Насколько цвет вещества высветляется к белому, в процентах.
     *
     * <p>Без этого над лужей висит сочное зелёное пятно: цвет эффекта вещества рассчитан на
     * иконку зелья, а не на дым. Настоящий пар бледный, и без высветления он выглядит как
     * краска, а не как воздух.
     */
    private static final int COLOR_WHITENING = 55;

    private static int tick;

    /**
     * Кто уже получил дозу в этом обходе.
     *
     * <p>Обход идёт от игроков, а не от источников, поэтому одна и та же сущность попадает в
     * зону поиска столько раз, сколько игроков стоит рядом. Без этого напарник в защите
     * получал бы дозу, а его товарищ рядом - втрое больше от той же лужи.
     */
    private static final Set<UUID> dosed = new HashSet<>();

    /**
     * Чанки, уже обойдённые в текущем проходе дыма, по мирам.
     *
     * <p>Обход дыма идёт от игроков, и стоящие рядом игроки покрывали бы одни и те же чанки
     * несколько раз. Частицы при этом улетали бы несколькими одинаковыми пакетами, а секции
     * проверялись бы повторно. Множество живёт один проход и очищается в его начале.
     */
    private static final Map<ServerLevel, Set<Long>> vaporChunks = new HashMap<>();

    /** Объединённые вертикальные границы чанков текущего прохода дыма, по мирам. */
    private static final Map<ServerLevel, int[]> vaporVertical = new HashMap<>();

    private CbcGcAgentVapor() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        // Новое газовое поле само считает дозу и дым. Старый проход остаётся как fallback:
        // в конфиге gas_field.enabled=false можно вернуться к нему без пересборки.
        if (CbcGcConfig.gasFieldEnabled()) {
            return;
        }
        tick++;
        MinecraftServer server = event.getServer();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();

        if (tick % SCAN_PERIOD == 0) {
            dosed.clear();
            for (ServerPlayer anchor : players) {
                doseAround(anchor);
            }
        }
        if (tick % VISUAL_SCAN_PERIOD == 0) {
            visualPass(players);
        }
    }

    /**
     * Обход окрестностей одного игрока: ищет источники пара и раздаёт дозу тем, кто под ними стоит.
     *
     * <p>Обход идёт от игрока, а не от мира, потому что мир бесконечен, а игроки всегда рядом
     * с интересами. Цена - куб примерно 10x11x10 блоков каждые {@link #SCAN_PERIOD} тиков на
     * игрока.
     *
     * <p>Выход по отсутствию живых существ рядом - законный: если рядом никого нет, дозы
     * всё равно никому не будет, а дым раздаёт отдельный, более широкий проход.
     *
     * <p><b>Из всех источников выигрывает ближайший</b>, а не первый найденный. Раньше
     * сущность забирала эффект у первого блока, до которого дошёл обход, то есть у нижнего по
     * координатам: между лужей иприта и чашей с хлором выбор выпадал по порядку обхода, а не
     * по тому, что ближе к человеку. Две лужи в одной комнате — обычное дело для этого мода,
     * и по координатам выбирать эффект было попросту неправильно.
     */
    private static void doseAround(ServerPlayer anchor) {
        Level level = anchor.level();
        AABB box = anchor.getBoundingBox().inflate(CbcGcCwaFluids.MAX_DOSE_REACH);
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, box);
        if (near.isEmpty()) {
            return;
        }

        Map<UUID, Candidate> nearest = new HashMap<>();
        forEachCandidate(level, box, pos -> {
            CbcGcCwaFluids.Source source = agentAt(level, pos);
            if (source == null) {
                return;
            }

            // Пар копится в воздухе над источником. Если сверху что-то есть, скопиться ему
            // негде: под крышей он и должен стоять, а на улице - рассеиваться.
            BlockPos vaporPos = pos.above();
            if (!level.getBlockState(vaporPos).isAir()) {
                return;
            }

            Vec3 from = Vec3.atCenterOf(vaporPos);
            for (LivingEntity entity : near) {
                // Радиус берётся из вещества и уменьшается вдвое для бака: из чаши пар не
                // дотягивается до того, до кого дотянулся бы от лужи того же состава.
                double reach = CbcGcCwaFluids.doseReach(source.agent(), source.contained());
                if (!entity.getBoundingBox().inflate(reach).contains(from)) {
                    continue;
                }
                double distance = from.distanceToSqr(targetOf(entity));
                Candidate current = nearest.get(entity.getUUID());
                if (current == null || distance < current.distance()) {
                    // Позиция курсора переиспользуется, поэтому в запись кладётся копия.
                    nearest.put(entity.getUUID(),
                            new Candidate(entity, source, from, distance, pos.immutable()));
                }
            }
        });

        for (Candidate candidate : nearest.values()) {
            if (dosed.add(candidate.entity().getUUID())) {
                dose(level, candidate);
            }
        }
    }

    /**
     * Ближайший источник пара для одной сущности.
     *
     * @param entity   под кем доза
     * @param source   вещество и откуда оно: лужа или бак
     * @param vapor    центр пара над источником, откуда идёт луч до сущности
     * @param distance квадрат расстояния до центра торса: сравнивать источники
     * @param block    блок источника, он же идёт в проверку «горит ли вещество»
     */
    private record Candidate(LivingEntity entity, CbcGcCwaFluids.Source source, Vec3 vapor,
                            double distance, BlockPos block) {
    }

    /**
     * Обход окрестностей ради дыма: та же проверка источников, но в кубе в десять раз шире и
     * без раздачи дозы.
     *
     * <p>Два обхода разведены намеренно. Объединённый обход был дешевле, но у него была
     * побочная связь: дым появлялся только там, где кто-то уже дозировался, то есть в
     * радиусе {@link CbcGcCwaFluids#MAX_DOSE_REACH} от игрока и только если рядом есть живое существо. Лужа с
     * хлором на полу цеха, от которой все разошлись, выглядела сухой.
     *
     * <p><b>Чанк сканируется один раз на проход, а не на игрока.</b> Раньше при четырёх
     * стоящих рядом игроках один и тот же куб обходился четыре раза и столько же раз
     * отправлялись одни и те же частицы. Теперь сначала собирается объединение чанков и
     * вертикальных границ всех игроков, а затем каждый чанк обходится ровно один раз.
     * {@code sendParticles} сам рассылает пакет всем игрокам в радиусе видимости, поэтому
     * одного обхода хватает на всех.
     *
     * <p>Чанк обходится целиком по горизонтали, а не обрезается по боксу игрока: иначе
     * соседний игрок пропускал бы часть чанка, которую уже «занял» первый, и на границе
     * чанков навсегда оставались бы сухие полосы.
     */
    private static void visualPass(List<ServerPlayer> players) {
        vaporChunks.clear();
        vaporVertical.clear();

        for (ServerPlayer player : players) {
            ServerLevel level = player.serverLevel();
            AABB box = player.getBoundingBox().inflate(VISUAL_REACH);
            Set<Long> chunks = vaporChunks.computeIfAbsent(level, key -> new HashSet<>());

            int minChunkX = SectionPos.blockToSectionCoord(Mth.floor(box.minX));
            int maxChunkX = SectionPos.blockToSectionCoord(Mth.floor(box.maxX));
            int minChunkZ = SectionPos.blockToSectionCoord(Mth.floor(box.minZ));
            int maxChunkZ = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ));
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                    chunks.add(ChunkPos.asLong(chunkX, chunkZ));
                }
            }

            int[] range = vaporVertical.computeIfAbsent(level,
                    key -> new int[]{Integer.MAX_VALUE, Integer.MIN_VALUE});
            range[0] = Math.min(range[0], Mth.floor(box.minY));
            range[1] = Math.max(range[1], Mth.floor(box.maxY));
        }

        for (Map.Entry<ServerLevel, Set<Long>> entry : vaporChunks.entrySet()) {
            ServerLevel level = entry.getKey();
            int[] range = vaporVertical.get(level);
            for (long key : entry.getValue()) {
                forEachCandidateInChunk(level, ChunkPos.getX(key), ChunkPos.getZ(key),
                        range[0], range[1], pos -> {
                            CbcGcCwaFluids.Source source = agentAt(level, pos);
                            if (source == null || source.sealed()) {
                                return;
                            }
                            BlockPos vaporPos = pos.above();
                            if (!level.getBlockState(vaporPos).isAir()) {
                                return;
                            }
                            sendVapor(level, vaporPos, source.agent());
                        });
            }
        }
    }

    /**
     * Обход блока-кандидата в кубе, с отсевом на уровне секций.
     *
     * <p>Раньше здесь был {@code BlockPos.betweenClosed} по всему кубу: радиус 20 — это
     * 41x41x41, около 69 тысяч чтений {@code getBlockState} на игрока в секунду. Почти все
     * они впустую: в обычном мире пар может дать только наш блок-жидкость или машина с
     * сущностью блока, а камня и воздуха в кубе абсолютное большинство.
     *
     * <p>Секция 16x16x16 хранит палитру состояний, и {@link LevelChunkSection#maybeHas}
     * отвечает на вопрос «встречается ли здесь хоть одно такое состояние» без обхода 4096
     * блоков. Секция, в палитре которой нет ни нашей жидкости, ни блока с сущностью,
     * пропускается целиком. Если же палитра подходящая, обходятся только блоки пересечения
     * секции с кубом.
     *
     * <p>Это не меняет результат: пропускается ровно то, где источника заведомо быть не
     * может. Чанк, который ещё не загружен, тоже пропускается: грузить его ради пара нельзя.
     *
     * <p>Курсор переиспользуется, поэтому посетитель не должен сохранять позицию — если она
     * нужна дольше вызова, её надо скопировать через {@link BlockPos#immutable()}.
     */
    private static void forEachCandidate(Level level, AABB box, BlockConsumer action) {
        int minX = Mth.floor(box.minX);
        int minY = Mth.floor(box.minY);
        int minZ = Mth.floor(box.minZ);
        int maxX = Mth.floor(box.maxX);
        int maxY = Mth.floor(box.maxY);
        int maxZ = Mth.floor(box.maxZ);

        int minChunkX = SectionPos.blockToSectionCoord(minX);
        int maxChunkX = SectionPos.blockToSectionCoord(maxX);
        int minChunkZ = SectionPos.blockToSectionCoord(minZ);
        int maxChunkZ = SectionPos.blockToSectionCoord(maxZ);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                int chunkMinX = chunkX << 4;
                int chunkMinZ = chunkZ << 4;
                scanChunk(level, chunkX, chunkZ,
                        Math.max(minX, chunkMinX), Math.min(maxX, chunkMinX + 15),
                        Math.max(minZ, chunkMinZ), Math.min(maxZ, chunkMinZ + 15),
                        minY, maxY, action);
            }
        }
    }

    /** То же, но чанк обходится целиком по горизонтали; вертикаль задаётся отдельно. */
    private static void forEachCandidateInChunk(Level level, int chunkX, int chunkZ,
                                                int minY, int maxY, BlockConsumer action) {
        int chunkMinX = chunkX << 4;
        int chunkMinZ = chunkZ << 4;
        scanChunk(level, chunkX, chunkZ, chunkMinX, chunkMinX + 15,
                chunkMinZ, chunkMinZ + 15, minY, maxY, action);
    }

    /**
     * Один чанк: отсев по палитре секций и обход только подходящих секций.
     *
     * @param x0..x1, z0..z1 горизонтальные границы внутри чанка
     * @param minY..maxY     вертикальные границы обхода
     */
    private static void scanChunk(Level level, int chunkX, int chunkZ,
                                  int x0, int x1, int z0, int z1,
                                  int minY, int maxY, BlockConsumer action) {
        if (!level.hasChunk(chunkX, chunkZ)) {
            return;
        }
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        LevelChunkSection[] sections = chunk.getSections();
        int minSection = level.getSectionIndex(minY);
        int maxSection = level.getSectionIndex(maxY);

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int index = minSection; index <= maxSection; index++) {
            if (index < 0 || index >= sections.length) {
                continue;
            }
            if (!sections[index].maybeHas(CbcGcAgentVapor::mayHoldSource)) {
                continue;
            }
            int baseY = level.getSectionYFromSectionIndex(index) << 4;
            int y0 = Math.max(minY, baseY);
            int y1 = Math.min(maxY, baseY + 15);
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    for (int x = x0; x <= x1; x++) {
                        action.accept(cursor.set(x, y, z));
                    }
                }
            }
        }
    }

    /**
     * Может ли это состояние быть источником пара: наша жидкость или блок с сущностью.
     *
     * <p>Проверка идёт по палитре секции, поэтому вызывается редко, но по каждому
     * встречающемуся состоянию. Точный список веществ здесь не дублируется: он берётся из
     * реестра через {@link CbcGcCwaFluids#agent}, иначе палитра разошлась бы с реестром.
     */
    private static boolean mayHoldSource(BlockState state) {
        if (state.hasBlockEntity()) {
            return true;
        }
        FluidState fluid = state.getFluidState();
        return !fluid.isEmpty()
                && CbcGcCwaFluids.agent(CbcGcCwaFluids.agentKeyOf(fluid)) != null;
    }

    /** Посетитель блока; позиция — переиспользуемый курсор, см. {@link #forEachCandidate}. */
    @FunctionalInterface
    private interface BlockConsumer {
        void accept(BlockPos pos);
    }

    /**
     * Агент, который дымит с этого блока, или {@code null}: не наше вещество, не то самое
     * вещество, либо блок вообще не источник.
     *
     * <p>Три вида источника разбираются по-разному, потому что лежат в разных местах:
     * <ul>
     *   <li><b>лужа</b> - сам блок является нашей жидкостью, достаточно {@code getFluidState};</li>
     *   <li><b>миксер</b> - сущность блока, у неё спросить, что он варит, см.
     *       {@link AluminumMixerBlockEntity#vaporAgent()};</li>
     *   <li><b>чаша</b> - сущность блока с баком, вещество лежит внутри, а не в блоке, поэтому
     *       нужен обход танков; сосуд герметичный, и {@link CbcGcCwaFluids.Source#sealed()} у
     *       такого источника истинно - дыма над ним нет.</li>
     * </ul>
     *
     * <p>Про чашу под миксером отдельной заботы нет: она и так находится этим же поиском по
     * баку, так что «пока продукт в чаше» покрывается само собой, без отдельного кода.
     *
     * <p>Герметичность сосуда - не то же самое, что {@code contained}, поэтому и у миксера, и
     * у чаши она своя: алюминиевая чаша закрыта наглухо и пара над ней нет вовсе, а миксер
     * открыт и дымит сам собой, пока варит. Иначе пришлось бы отсекать чашу по признаку
     * «сосуд», и под нём исчез бы и миксер, который дымить обязан.
     */
    private static CbcGcCwaFluids.Source agentAt(Level level, BlockPos pos) {
        BlockState blockState = level.getBlockState(pos);
        FluidState state = blockState.getFluidState();
        if (!state.isEmpty()) {
            CbcGcCwaFluids.Agent agent = CbcGcCwaFluids.agent(CbcGcCwaFluids.agentKeyOf(state));
            return vaporSource(agent, false, false);
        }

        // Проверка именно на наличие сущности блока, а не на null: обход дыма проходит десятки
        // тысяч блоков на игрока, и без неё каждый камень и стена тащили бы на себе ещё и
        // поиск баков по capability. Источники - это наши машины, а у машин сущность есть.
        if (!blockState.hasBlockEntity()) {
            return null;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return null;
        }
        if (blockEntity instanceof AluminumMixerBlockEntity mixer) {
            // Миксер держит не то, что залито в блок, а то, что варит по текущему рецепту,
            // поэтому у него своя проверка. Чаша под ним находится обходом баков сама.
            return vaporSource(mixer.vaporAgent(), true, false);
        }
        return vaporSource(CbcGcCwaFluids.containedSourceAt(level, pos));
    }

    /**
     * Пропускает всё, что не дымит, и всё, что не нашлось вовсе.
     *
     * <p>Список дымящих веществ не хранится отдельно: им считается агент с непустым
     * {@link CbcGcCwaFluids.Agent#vapor()}. Вторая копия этого списка в этом классе
     * разъехалась бы с реестром веществ, и вещество дымило бы вопреки себе или наоборот.
     *
     * <p>Отсев общий для всех трёх видов источника, чтобы лужа, миксер и чаша дымили по
     * одному правилу: каждый проверяет себя сам, а этот метод отсекает не дымящее.
     *
     * <p>Перегрузка принимает и {@code null} - блок без сущности нашёлся в первую очередь,
     * и обычный камень доходит сюда с пустым веществом чаще, чем с настоящим.
     */
    private static CbcGcCwaFluids.Source vaporSource(CbcGcCwaFluids.Agent agent, boolean contained,
            boolean sealed) {
        return agent != null && agent.vapor() != null
                ? new CbcGcCwaFluids.Source(agent, contained, sealed)
                : null;
    }

    private static CbcGcCwaFluids.Source vaporSource(CbcGcCwaFluids.Source source) {
        return source == null ? null
                : vaporSource(source.agent(), source.contained(), source.sealed());
    }

    /**
     * Одна доза: тот, кто под паром без стены между собой и паром, получает эффект вещества.
     *
     * <p>Противогаз здесь уже не проверяется: решение «чем сущность защищена от этого пути»
     * принимается в {@link CbcGcCwaFluids#apply}, откуда его нельзя пропустить. Своя проверка
     * здесь означала бы, что маска защищает от пара, но не от касания того же вещества под
     * ногами, а потом ещё и от того, что принесено в зелье.
     */
    private static void dose(Level level, Candidate candidate) {
        LivingEntity entity = candidate.entity();
        CbcGcCwaFluids.Agent agent = candidate.source().agent();
        if (!entity.isAlive() || entity.isSpectator()) {
            return;
        }

        // Стены держат пар. Без этой проверки закрытая комната не спасла бы, а это вся затея.
        Vec3 target = targetOf(entity);
        ClipContext clip = new ClipContext(candidate.vapor(), target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, entity);
        if (level.clip(clip).getType() != HitResult.Type.MISS) {
            return;
        }

        CbcGcCwaFluids.apply(entity, agent,
                CbcGcCwaFluids.isSourceBurning(level, candidate.block(), agent),
                CbcGcCwaFluids.Exposure.VAPOR, SCAN_PERIOD);
    }

    /**
     * Центр торса сущности.
     *
     * <p>Одна и та же точка и для сравнения источников, и для луча до сущности: мерить
     * расстояние до одной точки, а проверять стену до другой было бы расхождением, которое
     * проявилось бы ровно тогда, когда два источника стоят рядом.
     */
    private static Vec3 targetOf(LivingEntity entity) {
        return entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
    }

    /**
     * Выпуск дымки над источником. Частицы уходят клиентам и рисуются там сами, см.
     * {@link CbcGcVaporParticle}.
     *
     * <p>Плотность, ширину облака и размер частицы берёт само вещество из
     * {@link CbcGcCwaFluids.VaporShape}: насколько летучая лужа, настолько и густой над ней
     * дым. Одинаковый дым у каждого вещества был бы враньём - фосген ползёт по полу тяжёлыми
     * клубами, а метан уходит вверх, и разница считается от температуры кипения и молярной
     * массы, см. таблицу в {@code CbcGcCwaFluids}.
     *
     * <p>Первый аргумент у {@code sendParticles} - сами параметры, дальше - точка, сколько
     * штук, разброс по каждой оси и скорость. Скорость тут нулевая и намеренно: движение у
     * дымки задаёт сама частица, иначе она вела бы себя не как пар, а как перелетающий шар.
     */
    private static void sendVapor(Level level, BlockPos pos, CbcGcCwaFluids.Agent agent) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        CbcGcCwaFluids.VaporShape vapor = agent.vapor();
        CbcGcVaporParticleOptions options =
                new CbcGcVaporParticleOptions(vaporColor(agent.effect().value().getColor()), vapor.scale());
        serverLevel.sendParticles(options, pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D,
                vapor.particles(), vapor.spread(), vapor.verticalSpread(), vapor.spread(), 0.0D);
    }

    /**
     * Цвет вещества, высветленный к белому, чтобы дым был бледным.
     *
     * <p>Альфа сюда не входит: её задаёт частица, а в {@link CbcGcVaporParticleOptions} она
     * передаётся отдельным полем и в цвете просто отбрасывается маской {@code 0xFFFFFF}.
     */
    private static int vaporColor(int color) {
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;
        red += (255 - red) * COLOR_WHITENING / 100;
        green += (255 - green) * COLOR_WHITENING / 100;
        blue += (255 - blue) * COLOR_WHITENING / 100;
        return (red << 16) | (green << 8) | blue;
    }
}
