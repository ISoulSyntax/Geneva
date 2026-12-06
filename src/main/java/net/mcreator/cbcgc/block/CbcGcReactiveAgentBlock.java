package net.mcreator.cbcgc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions;

import java.util.List;
import java.util.function.Supplier;

/**
 * Блок-лужа вещества, которое умеет реагировать на огонь.
 *
 * <p>От прочих веществ отличается ровно одним свойством состояния —
 * {@link #BURNING}, — и тем, что это свойство видно всем, кто смотрит на лужу: клиенту,
 * сохранению мира и движку света. На этом держатся сразу три вещи, и по отдельности ни одну
 * из них не сделать проще.
 *
 * <h2>Почему «горит» хранится в состоянии блока</h2>
 * <p>Вариантов было три: своя сущность, список позиций на сервере и флаг в состоянии блока.
 * <ul>
 *   <li><b>Сущность на каждый горящий блок</b> — сотни сущностей на одну лужу от снаряда,
 *       плюс своя отрисовка, плюс своя NBT. Отброшено.</li>
 *   <li><b>Список позиций в статике</b> — не переживает ни выгрузку чанка, ни перезапуск
 *       мира: пожар, который игрок оставил на ночь, утром исчез бы. Отброшено.</li>
 *   <li><b>Флаг в состоянии блока</b> — лежит в том же чанке, что и сама лужа, поэтому
 *       сохраняется, загружается и уходит клиенту сам, без единой строчки кода.</li>
 * </ul>
 *
 * <h2>Почему горит именно блок, а не огонь поверх</h2>
 * <p>Ванильный огонь требует под собой опору: {@code FireBlock#canSurvive} проверяет
 * {@code isFaceSturdy}, а у блока-жидкости формы столкновения нет, огонь на нём бы
 * погас. Поставить огонь поверх тоже нельзя: огонь, растущий по луже, сжёг бы её, то
 * есть уничтожил вещество — ровно то, чего лужа не должна позволять никому, кроме
 * ведра. Поэтому блок не поджигает и не горит сам, а <i>изображает</i> горение: светит,
 * дымит и поджигает соседей. Урон и поджог сущностей делает уже существующий эффект
 * пропитки напалмом, дублировать его не нужно.
 *
 * <h2>Откуда берётся свет</h2>
 * <p>Из {@code Properties#lightLevel} в конструкторе базового блока. Свет считает не
 * блок, а состояние, и величина кэшируется один раз при создании состояния, поэтому
 * переопределить её методом у блока нельзя — только свойствами. Тогда и состояние, и
 * свет меняются одним и тем же вызовом {@code Level#setBlock}, и пересчёт света
 * {@code LevelChunk#setBlockState} делает сам.
 *
 * <h2>Сколько частиц и почему именно столько</h2>
 * <p>Клиент вызывает {@code animateTick} для случайных блоков рядом с игроком: 1334 раза
 * на кадр в двух зонах, то есть на практике около трёх вызовов в секунду на горящий блок.
 * Поэтому за один вызов выдаётся сразу несколько частиц разных видов — по одной мелкой
 * в каждом вызове, остальные по жребию, — иначе огонь выглядел бы как редкие отдельные
 * искры, а не как горящая жидкость.
 *
 * <p>Напалм горит жёлтым пламенем с чёрным дымом, а не синим: {@code SOUL_FIRE_FLAME} и
 * {@code CAMPFIRE_COSY_SMOKE} оставлены для горения гримуара, здесь их не бывает.
 */
public class CbcGcReactiveAgentBlock
extends CbcGcAgentBlock {

    /**
     * Горит ли вещество.
     *
     * <p>Имя состояния попадает прямо в файл {@code blockstates}, поэтому оно читается
     * словами: {@code "burning=true"}, а не абстрактное {@code lit=true}.
     *
     * <p>Значение по умолчанию у этого свойства получается {@code true} — см. разбор в
     * конструкторе ниже. Исправляется там же, а здесь о нём важно помнить: нельзя полагаться
     * на {@code false} по умолчанию, {@code defaultBlockState()} без правки даёт горящую лужу.
     */
    public static final BooleanProperty BURNING = BooleanProperty.create("burning");

    /** Горение напалма — источник света в полную силу, как у костра. */
    private static final int BURNING_LIGHT = 15;

    /** Сажа, что остаётся от горения: уголь, а не пепел, потому что напалм горит коптяще. */
    private static final ParticleOptions SOOT = new BlockParticleOption(ParticleTypes.FALLING_DUST,
        net.minecraft.world.level.block.Blocks.COAL_BLOCK.defaultBlockState());

    /**
     * Четыре грани, с которых пламя может выглянуть наружу.
     *
     * <p>Вниз не берём: под лужей земля, высунуться некуда. Вверх — отдельная постоянная
     * часть, там горит вся поверхность.
     */
    private static final List<Direction> SIDE_DIRECTIONS =
        List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    /** Вероятность, в процентах, что за один вызов язык выйдет на конкретную боковую грань. */
    private static final int SIDE_FLAME_CHANCE_PERCENT = 15;

    /**
     * Сколько вещества успевает выгореть, прежде чем пламя гаснет.
     *
     * <p>Минута — это не круглое число, взятое ради круглости, а длина, при которой лужа
     * успевает сделать своё дело и сгореть дотла. Короче минуты — игрок не успевает ни
     * поджечь, ни отойти, и напалм превращается в бесполезную вспышку. Дольше — лужа
     * перестаёт быть напалмом и становится вечным огнём, что неправда: горящее вещество
     * расходуется, и лужа обязана кончиться.
     */
    public static final int BURN_OUT_TICKS = 20 * 60;

    /**
     * <p><b>Почему конструктор перерегистрирует состояние по умолчанию.</b>
     *
     * <p>У {@link BooleanProperty} в этой версии игры возможные значения идут в порядке
     * {@code ImmutableSet.of(true, false)}, то есть первым идёт {@code true}. Состояние по
     * умолчанию — это первое состояние определения ({@code StateDefinition#any()}), а значит
     * для любого булева свойства, созданного без указания значения, по умолчанию получается
     * {@code true}.
     *
     * <p>Само по себе это ловушка, на которую попадает любой мод: {@code LiquidBlock} в своём
     * конструкторе регистрирует состояние по умолчанию как {@code any().setValue(LEVEL, 0)},
     * а {@code BaseFlowingFluid#createLegacyBlock} создаёт состояние лужи как
     * {@code defaultBlockState().setValue(LEVEL, ...)} — то есть {@code BURNING} там просто
     * не упоминается и молча берётся дефолтным. В итоге любая свежевылитая лужа рождалась
     * сразу горящей: и ведром, и разливом снаряда, и обычным растеканием жидкости.
     *
     * <p>Проверено на живом мире: нитроглицерин, который поджечь нечем, тоже появлялся с
     * {@code burning=true} — доказательство, что значение приходит из умолчания, а не из
     * поджога.
     *
     * <p>Лечится одной строкой в конструкторе. {@code registerDefaultState} объявлен
     * {@code final}, но повторный вызов не запрещает — он просто перезаписывает поле, — так
     * что состояние по умолчанию можно переопределить точно и один раз, вместо того чтобы
     * доделывать каждую точку постановки блока отдельно.
     */
    public CbcGcReactiveAgentBlock(Supplier<? extends FlowingFluid> fluidSupplier, String agentKey) {
        super(fluidSupplier, agentKey,
            properties -> properties.lightLevel(
                state -> state.getValue(BURNING) ? BURNING_LIGHT : 0));
        registerDefaultState(defaultBlockState().setValue(BURNING, false));
    }

    /**
     * В свойства состояния добавляется флаг горения.
     *
     * <p>Обратите внимание: определение состояний собирает конструктор {@code Block}, а не
     * регистрация, поэтому переопределение работает само собой и срабатывает до того, как
     * зарегистрируется хоть один блок. Отсюда и невозможность добавить свойство «после»
     * — их можно только объявить здесь.
     */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BURNING);
    }

    /**
     * Огонь рядом.
     *
     * <p>Основной путь поджога: {@code neighborChanged} прилетает и когда огонь поставили
     * рядом, и когда огонь до лужи дорос, и когда подтекла лава.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level instanceof ServerLevel serverLevel) {
            CbcGcIgnitionReactions.onIgnitionCheck(serverLevel, pos, state);
        }
    }

    /**
     * Проверка поджога, сделанная по тику жидкости.
     *
     * <p>Сюда попадают все тики жидкости, а не только отложенные: и растекание напалма
     * планирует свой тик каждые двадцать шагов, и постановка планирует ещё один, нулевой,
     * специально ради проверки огня. Проверка идемпотентна — уже горящая лужа просто
     * выходит, — поэтому лишний вызов ей не вреден.
     *
     * <p>Горячие лужи пропускаются: их поджигать уже нечего, а выгоранием занимается
     * блочный тик. Ошибкой было бы проверять и их — так горящий напалм поджигал бы сам
     * себя заново на каждом тике жидкости, а с ним и всё, что рядом, двадцать раз в
     * секунду.
     */
    public static void onFluidTick(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState state = serverLevel.getBlockState(pos);
        if (state.getBlock() instanceof CbcGcReactiveAgentBlock && !state.getValue(BURNING)) {
            CbcGcIgnitionReactions.onIgnitionCheck(serverLevel, pos, state);
        }
    }

    /**
     * Лужа только что поставлена: проверяем, не горит ли уже вокруг.
     *
     * <p>Без этой проверки есть незакрытая дыра, и она ровно в том, о чём просил игрок:
     * огонь, поставленный <i>до</i> лужи, ничем не изменится, и уведомления соседям не
     * пошлёт — а луже, чтобы загореться, нужно узнать про огонь самой. Стоящий рядом
     * костёр и уже разгоревшееся пламя молчат до тех пор, пока сами не изменятся, то есть
     * на палубу ведра напалма можно было бы вылить вообще без последствий.
     *
     * <p>Проверка уезжает в тик жидкости, и это не для красоты и не из лени: {@code onPlace}
     * приходит изнутри {@code Level#setBlock}, то есть в момент, когда мир меняется, и ставить
     * блоки оттуда нельзя. Но уезжать дальше тика тоже нельзя.
     *
     * <p>Клиенту состояние блока уходит из {@code ServerChunkCache#tick()}, а тики жидкостей
     * выполняются в том же тике уровня раньше. Проверка, попавшая в их очередь,
     * попадёт и в ту же отправку, и клиент получит только итог. Проверка, сделанная позже — а
     * {@code ServerTickEvent.Post} стреляется уже после отправки, — попадёт в следующую, и
     * игрок увидит лужу сначала холодной и только потом горящей. Раньше проверка была именно
     * такой, поздней, и напалм при растекании заметно мелькал обычным.
     *
     * <p>Задержка {@code 0} означает «этим же тиком»: постановка из ведра происходит при
     * обработке действия игрока, до тика уровня, поэтому тик жидкости успевает сработать
     * до отправки пакетов.
     *
     * <p>Каждому состоянию — свой планировщик, и в этом весь смысл метода. Блочный тик у
     * блока значит только выгорание, тик жидкости — только проверку огня; держать обе задачи
     * в блочном тике было нельзя, он не помнит, какой из двух запланированных сработал.
     * Отдельно стоящего счётчика горения у блока нет
     * намеренно: он означал бы, что каждую секунду горения состояние меняется и чанк
     * переписывается, а блоков в луже от снаряда десятки. Отложенный блочный тик хранится в
     * чанке вместе с ним, переживает перезапуск и не требует ни строчки сохранения.
     *
     * <p>Горящей луже тик планируется один раз на переход состояния, и
     * {@link #justCaughtFire} следит за тем, чтобы это было «один раз», а не на каждую
     * смену. Холодному блоку нужен нулевой тик <i>жидкости</i> — проверить огонь вокруг; он
     * безвреден, если случится лишний раз, потому что проверка идемпотентна.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) {
            if (state.getValue(BURNING)) {
                if (justCaughtFire(oldState)) {
                    serverLevel.scheduleTick(pos, this, BURN_OUT_TICKS);
                }
            } else {
                serverLevel.scheduleTick(pos, state.getFluidState().getType(), 0);
            }
        }
    }

    /**
     * Лучше только что воспламенилась, а не горела уже.
     *
     * <p>{@code onPlace} приходит при <i>любой</i> смене состояния того же блока, а не только
     * при постановке. Поэтому без этой проверки смена уровня жидкости на горящей луже
     * сдвигала бы срок выгорания заново, и лужа с мест, где вода всё время плещется, горела
     * бы не минуту, а неограниченно долго.
     */
    private boolean justCaughtFire(BlockState oldState) {
        return !(oldState.getBlock() instanceof CbcGcReactiveAgentBlock) || !oldState.getValue(BURNING);
    }

    /**
     * Блочный тик лужи — это ровно одно: догореть и уйти.
     *
     * <p>Проверки огня здесь нет и быть не должно: она живёт в тике жидкости
     * ({@link #onFluidTick}), и это не разделение по вкусу, а по необходимости. Блочный тик
     * не помнит, какой из запланированных на эту позицию тиков сработал, а отличить
     * «проверить, не поджечь ли» от «пора догорать» по состоянию блока нельзя. Пока обе
     * задачи жили здесь, напалм из снаряда вспыхивал и через мгновение исчезал: лужа
     * ставилась холодной, тут же поджигалась, и вместе с ней оставался несработавший
     * нулевой тик — он приходил следующим тиком, видел блок горящим и объявлял его
     * выгоревшим за двадцать секунд до срока.
     *
     * <p>Теперь холодной луже блочный тик не достаётся вовсе, так что состояние проверять
     * не на что. Проверку зовёт тот же метод, что и соседние обновления, — правило должно
     * быть одно, иначе пути разъедутся.
     */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (!state.getValue(BURNING)) {
            return;
        }
        burnOut(level, pos);
    }

    /**
     * Выгоревшее вещество уходит, оставляя после себя дым.
     *
     * <p>Горящий напалм минуту держит пламя, а потом выгорает: вещества становится не
     * столько, сколько огня, и к исходу минуты пламя гаснет, дым поднимается, лужи больше
     * нет. Именно так оно и бывает — напалм выгорает, а не горит вечно.
     *
     * <p>Убирается блок, а не превращается в золу. Оставлять что-то было бы куда
     * правдоподобнее — но тогда лужа оставалась бы блоком вещества на месте, и по
     * окружности стоял бы пояс пустоты там, где только что было пламя. Ни то, ни другое
     * не похоже на горящую лужу.
     *
     * <p>Звук и дым — по всей луже, а не по блоку. За минуту лужа успевает стать
     * десятками блоков, и если каждый гасить в свой момент, погасание растянулось бы на
     * добрую минуту тихого шипения. Один общий звук в момент, когда последний блок уходит,
     * читается куда яснее.
     */
    private static void burnOut(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.85F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
            6, 0.25, 0.25, 0.25, 0.01);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /**
     * Подстраховка на случай, когда соседнее обновление не пришло, рост пожара по луже
     * и звук горения.
     *
     * <p>Звук даётся на весь мир и крайне редко (примерно раз в восемь секунд на блок).
     * Чаще нельзя: лужа от снаряда — это несколько десятков горящих блоков рядом, и звук на
     * каждом превратил бы горещую лужу в ровное шипение без начала и конца.
     */
    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        CbcGcIgnitionReactions.onBlockRandomTick(level, pos, state, random);
        if (state.getValue(BURNING) && random.nextInt(160) == 0) {
            level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.AMBIENT, 0.35F,
                0.7F + random.nextFloat() * 0.3F);
        }
    }

    /**
     * Горящая жидкость: пламя, дым и сажа над лужей, языки пламени по бокам.
     *
     * <p>Метод вызывается только клиентом и только для блоков рядом с игроком, поэтому
     * синхронизировать частицы с сервера не нужно: клиент и так знает, что блок горит,
     * из состояния блока.
     *
     * <p>Чернота дыма и сажи сделана частицами, а не затемнением текстуры: затемнить текстуру
     * нечем, она и так тёмная, а {@code LARGE_SMOKE} и угольная пыль рисуют ровно то, что
     * нужно, — жидкость, в которой сверху поднимается чёрный дым с языками пламени.
     *
     * <h2>Сверху всегда, по бокам изредка и только там, где есть куда высунуться</h2>
     * <p>Пламя вылезает из лужи над её поверхностью, поэтому сверху языки идут в каждом
     * вызове. Сбоку — другое: там не горит, там выглядывает. Поэтому по каждой из четырёх
     * сторон язык выходит в пятнадцати процентах вызовов, и только если рядом воздух.
     *
     * <p>Проверка на воздух не формальность. Блок лужи в углах и в нишах со всех сторон
     * окружён другими блоками лужи, и частица, выпущенная в камень, не видна, но стоит
     * клиенту отрисовку и трафик. При этом огонь в таком углу и не вылез бы: гореть
     * нечему, кислорода нет. Проверка на воздух — это одновременно и честная картинка,
     * и отсутствие бесполезной работы.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(BURNING)) {
            return;
        }

        // Сверху: два прохода, и это ровно вдвое больше прежнего. На палубе горит вся
        // поверхность, и одного выброса на вызов не хватало — горение выглядело жидким.
        emitTopLayer(level, pos, random);
        emitTopLayer(level, pos, random);

        // По бокам: язык пламени выходит на ту грань, за которой есть воздух
        for (Direction side : SIDE_DIRECTIONS) {
            if (random.nextInt(100) >= SIDE_FLAME_CHANCE_PERCENT) {
                continue;
            }
            if (!level.getBlockState(pos.relative(side)).isAir()) {
                continue;
            }
            double x = pos.getX() + 0.5 + side.getStepX() * 0.52;
            double y = pos.getY() + 0.4 + random.nextDouble() * 0.35;
            double z = pos.getZ() + 0.5 + side.getStepZ() * 0.52;
            level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z,
                side.getStepX() * 0.02, 0.03, side.getStepZ() * 0.02);
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.FLAME, x, y + 0.12, z,
                    side.getStepX() * 0.04, 0.05, side.getStepZ() * 0.04);
            }
        }
    }

    /**
     * Один проход пламени, дыма и сажи над поверхностью лужи.
     *
     * <p>Точка выброса — случайная по плоскости лужи и сразу над её поверхностью: огонь
     * идёт с поверхности жидкости, а не из середины блока.
     */
    private void emitTopLayer(Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.15 + random.nextDouble() * 0.7;
        double y = pos.getY() + 0.9;
        double z = pos.getZ() + 0.15 + random.nextDouble() * 0.7;

        // Мелкое пламя — в каждом вызове, это и есть само горение
        level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0.0, 0.02, 0.0);

        // Крупные языки пламени — в половине вызовов
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.FLAME, x, y + 0.15, z,
                (random.nextDouble() - 0.5) * 0.08, 0.06, (random.nextDouble() - 0.5) * 0.08);
        }

        // Чёрный дым столбом: напалм дымит сильнее, чем горит, иначе это выглядит как костёр
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.3, z,
                (random.nextDouble() - 0.5) * 0.04, 0.1, (random.nextDouble() - 0.5) * 0.04);
        }

        // Копоть: угольная пыль, оседающая хлопьями, — от неё горимая жидкость и выглядит
        // коптящей, а не просто светящейся
        if (random.nextInt(20) == 0) {
            level.addParticle(SOOT, x, y + 0.5, z, (random.nextDouble() - 0.5) * 0.1, -0.05, (random.nextDouble() - 0.5) * 0.1);
        }
    }

}
