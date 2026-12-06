package net.mcreator.cbcgc.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcReactiveAgentBlock;
import net.mcreator.cbcgc.config.CbcGcConfig;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCannonPropellantBlock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Что делает разлитое вещество, когда рядом с ним огонь или взрыв.
 *
 * <p>Раньше вещество было инертным: лужа напалма лежала мокрым тёмным пятном, лужа
 * нитроглицерина — такой же мокрым пятном, и ни то ни другое не реагировало ни на что.
 * Это неверно с точки зрения химии, причём верно не в пользу игрока: напалм горит, а
 * нитроглицерин детонирует, и оба вещества именно для того и применяются. Здесь описано,
 * как именно.
 *
 * <h2>Три разные реакции, а не одна</h2>
 * <ul>
 *   <li><b>Горение</b> ({@link Reaction#BURN}) — напалм. Воспламенился и горит, пока
 *       вещество есть. Таймера горения нет намеренно: горящий напалм — это и есть
 *       горящий напалм, он не догорает за 30 секунд и не превращается в золу, а лужа
 *       остаётся лужей, пока её не сольют ведром.</li>
 *   <li><b>Детонация</b> ({@link Reaction#DETONATE}) — нитроглицерин. Воспламенился и
 *       тут же исчез, оставив воронку.</li>
 *   <li><b>Детонация от возмущения</b> ({@link Reaction#DETONATE_ON_DISTURB}) —
 *       ацетонпероксид. Спичка рядом его не берёт, зато берёт то, что до него дотронулось,
 *       и в первую очередь ноги. Подробнее — в самом перечислении реакций.</li>
 * </ul>
 *
 * <p>Разделение не в названиях, а в том, чем правила игры отличаются друг от друга.
 * Нитроглицерину нужен огонь, и это его сила: лужу можно поставить издалека и поджечь
 * потом. Ацетонпероксид огню не подчиняется, и это тоже его сила, но противоположная:
 * отойти от него нельзя, зато он срабатывает от того, чего игрок не считал поводом.
 * Свести их к одной реакции «реагирует на огонь» было бы проще на две строчки, и означало
 * бы оно ровно одно: что обступивший ацетонпероксид в безопасности. А он не в безопасности.
 *
 * <h2>Почему взрыв ищет нитроглицерин сам, а не наоборот</h2>
 * <p>У лужи вещества сопротивление взрыву 3 600 000 (см. {@code CbcGcAgentBlock}), и это
 * сделано намеренно, чтобы вещество нельзя было выбить взрывом. Побочный эффект: луч
 * {@code Explosion#explode()} гаснет на такой луже, не доходя до конца, и в списке
 * разрушенных блоков её не будет. Отсюда и решение искать её самим: событие
 * {@code ExplosionEvent.Detonate} даёт радиус и центр взрыва, а лужа ищется по шару
 * вокруг них. Это и честнее, чем «взорвалось то, что взрыв снёс»: волна дошла до лужи —
 * значит, до неё дошла.
 *
 * <p>Центр и радиус берутся у самого взрыва, поэтому цепочка работает и для кустарного
 * TNT, и для снарядов Create: Big Cannons: {@code CustomExplosion} у CBC лишь наследует
 * {@code Explosion}, а метод {@code explode()} не переопределяет, поэтому событие
 * приходит и от них.
 *
 * <h2>Почему подрыв отложен на тик</h2>
 * <p>Событие приходит изнутри {@code Explosion#explode()}, то есть в момент, когда мир
 * ещё не тронут. Ставить блоки и взрывать прямо оттуда нельзя. Поэтому подрыв
 * откладывается на тик через {@link CbcGcMod#queueServerWork(int, Runnable)} и
 * дополнительно ограничен по числу взрывов на тик: иначе вылитый ведром нитроглицерин
 * на полстраны разлетелся бы за один тик и подвесил игру. Ограничение заодно даёт то,
 * чего не даёт мгновенный подрыв: волну, которая ползёт по луже, а не щёлчок.
 *
 * <p>Ни одна очередь не может выстрелить в чужой мир: перед подрывом проверяется, что
 * блок загружен и всё ещё нитроглицерин. Волна, снёсшая лужу раньше, или ведро,
 * разобранное игроком за тик, просто вычеркнуты из очереди.
 */
public final class CbcGcIgnitionReactions {

    /** Чем вещество отвечает на огонь. */
    public enum Reaction {
        /** Воспламеняется и горит, пока вещество есть. */
        BURN,
        /** Воспламеняется и мгновенно взрывается, вещество при этом расходуется. */
        DETONATE,
        /**
         * Взрывается не от огня, а от того, что его потревожили.
         *
         * <p>Ацетонпероксид — первичное взрывчатое вещество, и отличается оно от
         * нитроглицерина именно этим. Нитроглицерин детонирует от искры, огня и удара,
         * но не от того, что мимо кто-то прошёл: лужа лежит и ждёт. Ацетонпероксид ждать
         * не умеет — кристаллы разрушаются от трения, удара и толчка, и подходят ноги
         * точно так же, как подошёл бы удар. Поэтому огонь для него не обязателен и даже
         * не главный повод: главный — прикосновение.
         */
        DETONATE_ON_DISTURB
    }

    /** Ключ напалма. Вынесен, потому что напалм — единственный, кто горит, и он же поджигает
     *  нитроглицерин: см. {@link #touchesBurningNapalm}. */
    private static final String NAPALM_KEY = "napalm";

    /** Ключ ацетонпероксида. Вынесен по той же причине, что и ключ напалма: вещество
     *  упоминается в реакции, в мощности подрыва и в списке причиняемого вреда. */
    private static final String ACETONE_PEROXIDE_KEY = "acetone_peroxide";

    /** Ключ нитроглицерина. Тот же довод: вещество фигурирует в подрыве чужой лужи взрывом
     *  и в собственном подрыве. */
    private static final String NITROGLYCERIN_KEY = "nitroglycerin";

    /** Ключи веществ, которые на что-то реагируют. Остальные восемнадцать по-прежнему инертны. */
    private static final Map<String, Reaction> REACTIONS = Map.of(
        NAPALM_KEY, Reaction.BURN,
        NITROGLYCERIN_KEY, Reaction.DETONATE,
        ACETONE_PEROXIDE_KEY, Reaction.DETONATE_ON_DISTURB
    );

    /**
     * Вещества, которые воспламеняются сами, будучи только что разбрызганы.
     *
     * <p>Напалм именно для этого и применяют: свежераспылённый он горит от любого
     * источника, включая разрыв собственного снаряда. Иначе напалм пришлось бы сначала
     * поджечь, а снаряд, который и так только что разорвался в этом месте, источником
     * зажигания быть не мог — и каждая бомба с напалмом оказывалась бы бесполезной.
     */
    private static final Set<String> SELF_IGNITING = Set.of(NAPALM_KEY);

    /**
     * Все 26 позиций вокруг блока: шесть граней, двенадцать рёбер и восемь углов.
     *
     * <p>Раньше проверка шла только по шести граням, и это было неверно. Факел ставят на
     * стену, а не на пол лужи: стоящий на полу факел — это сосед по грани, и с ним всё
     * работало, а вот факел на стене рядом с лужей оказывается по диагонали, то есть не
     * вплотную, и напалм от него не загорался вообще. Химически это неверно и так не должно
     * быть: пламя светит жаром и вокруг угла, а не только по нормали к поверхности.
     *
     * <p>Поэтому дальше одного блока не берём сознательно: радиус в один блок — это «стоит
     * вплотную или почти вплотную». Дальше поджиг шёл бы по всей комнате от одной свечи.
     */
    private static final List<BlockPos> NEIGHBOUR_OFFSETS = buildNeighbourOffsets();

    private static List<BlockPos> buildNeighbourOffsets() {
        List<BlockPos> offsets = new ArrayList<>(26);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        offsets.add(new BlockPos(dx, dy, dz));
                    }
                }
            }
        }
        return List.copyOf(offsets);
    }

    /**
     * Что считается огнём.
     *
     * <p>Лава включена наравне с огнём: она и есть расплавленное горнило, и
     * {@code LiquidBlock#onPlace} обновляет соседей при растекании, так что лава,
     * дотекая к луже, её действительно зажжёт.
     *
     * <p>Факелы стоят здесь по существу, а не для удобства: напалм для того и делают, что
     * его поджигают факелом, и не самовоспламеняющийся, а ждущий именно спички. Без
     * факелов в списке поджигать напалм было нечем, кроме как пустым костром или разлитой
     * лавой, — то есть ровно теми средствами, которых в походе нет.
     *
     * <p>Красный каменный факел включён вместе с обычными: это тот же факел, у которого
     * горит другое вещество, и огонь у него настоящий.
     *
     * <p>Свечи сюда же: пламя у них небольшое, но оно открытое.
     *
     * <p>Взрыв сюда намеренно не входит: до взрывов особая дорога
     * ({@link #onExplosion}), и смешивать два разных события в один список значило бы
     * залить одиночную лужу всеми взрывами мира подряд.
     */
    private static final Set<Block> IGNITION_SOURCES = Set.of(
        Blocks.FIRE,
        Blocks.LAVA,
        Blocks.CAMPFIRE,
        Blocks.SOUL_CAMPFIRE,
        Blocks.TORCH,
        Blocks.WALL_TORCH,
        Blocks.SOUL_TORCH,
        Blocks.SOUL_WALL_TORCH,
        Blocks.REDSTONE_TORCH,
        Blocks.CANDLE,
        Blocks.CANDLE_CAKE
    );

    /**
     * Сколько блоков вещества зажигает одна вспышка.
     *
     * <p>Обход в ширину по связанным блокам того же вещества, а не по радиусу: лужа
     * от снаряда — это один-два десятка блоков, и «вся жидкость вспыхивает» означает
     * всю лужу целиком. Ограничение нужно на случай, если вещество затечёт в длинную
     * канаву или в трубу Create, — иначе один поджог на дальнем конце конвейера
     * прошёл бы половину карты.
     */
    private static final int FLAME_SPREAD_BUDGET = 256;

    /** Сколько луж вещества подрывается за один серверный тик. */
    private static final int DETONATIONS_PER_TICK = 8;

    // Мощность подрыва лужи и заряда в сосуде: см. CbcGcConfig.

    /**
     * Пламя, вплотную касающееся вещества, в отличие от {@link #IGNITION_SOURCES}.
     *
     * <p>Разница тонкая, но она и есть вся суть ацетонпероксида. Факел рядом — это
     * излучение, и ацетонпероксид на него не реагирует: поджечь его спичкой нельзя, для
     * этого он и славится своей нечувствительностью. Блок огня или лавы, стоящий
     * вплотную или сверху, — это уже не излучение, а нагрев, и нагрев его берёт. Поэтому
     * {@code Reaction#DETONATE_ON_DISTURB} смотрит только сюда, а {@link #IGNITION_SOURCES}
     * не смотрит вовсе.
     */
    private static final Set<Block> FLAME_CONTACT = Set.of(
        Blocks.FIRE,
        Blocks.LAVA
    );

    /**
     * Ответ вещества на огонь либо {@code null}, если вещество на огонь не реагирует.
     *
     * <p>Единая точка, где решается, что вещество вообще опаснее огня, — чтобы
     * «инертных» веществ не пришлось искать по коду.
     */
    /**
     * Горит ли вещество в этом блоке — то есть каким оно сейчас ощущается.
     *
     * <p>Раньше здесь стояла обратная по смыслу проверка «действует ли вещество в этом
     * состоянии», и холодный напалм из неё выпадал: он не обжигал, поэтому его не
     * наносили вовсе. Это было неверно. Холодный напалм — густая маслянистая жидкость,
     * она липнет к одежде и коже, но не обжигает и без всякой спички не горит; пропитаться
     * ею — да, обжечься — нет. То есть холодный напалм наносит <em>пропитку</em> и не
     * наносит <em>горения</em>, и накладывать надо оба эффекта, но разные в зависимости от
     * того, горит лужа или нет.
     *
     * <p>Поэтому проверка больше не решает, наносить ли эффект (наносим всегда), а
     * выбирает, какой из двух накладывать. Для веществ вне {@link Reaction#BURN} ответа
     * нет: у них только один эффект, и он наносится всегда.
     */
    public static boolean isBurningAt(BlockGetter level, BlockPos pos, String agentKey) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CbcGcReactiveAgentBlock block
            && block.agentKey().equals(agentKey)
            && state.getValue(CbcGcReactiveAgentBlock.BURNING);
    }

    public static Reaction reactionOf(String agentKey) {
        return REACTIONS.get(agentKey);
    }

    /**
     * Лопается ли вещество само по себе: от огня, от прикосновения и от выстрела в него.
     *
     * <p>Ровно два вещества из двадцати — нитроглицерин и ацетонпероксид, см. таблицу
     * {@link #REACTIONS}. Остальные восемнадцать инертны: снаряд, пролетевший сквозь
     * лужу кислоты, не обязан ничего делать, потому что делать ей от него нечего.
     *
     * <p>Вынесено из {@link #detonate} в отдельное имя, потому что снаряд проверяет то же
     * самое <b>до</b> того, как решить, подрывать ли лужу: пуля проходит сквозь жидкость
     * и не натыкается на неё как на блок, поэтому отсев по типу вещества приходится делать
     * самому. Оставлять эту проверку копипастой значило бы иметь два места, где решается,
     * взрывается ли вещество.
     */
    public static boolean detonates(String agentKey) {
        Reaction reaction = REACTIONS.get(agentKey);
        return reaction == Reaction.DETONATE || reaction == Reaction.DETONATE_ON_DISTURB;
    }

    /** Является ли блок разлитым веществом, реагирующим на огонь, причём именно этим. */
    public static boolean isReactive(BlockState state, String agentKey) {
        return state.getBlock() instanceof CbcGcReactiveAgentBlock block && agentKey.equals(block.agentKey());
    }

    /**
     * Воспламеняет вещество сразу, если оно на это способно.
     *
     * <p>Вызывается при разливе боевым снарядом: напалм из снаряда обязан гореть сразу,
     * без чужой спички. Остальные вещества игнорируются, поэтому напалм и есть
     * единственный, кто сюда приходит.
     */
    public static void igniteIfSelfIgniting(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CbcGcReactiveAgentBlock block)
            || !SELF_IGNITING.contains(block.agentKey())
            || state.getValue(CbcGcReactiveAgentBlock.BURNING)) {
            return;
        }
        ignite(level, pos, state);
    }

    /**
     * Проверяет лужу на огонь вплотную.
     *
     * <p>Единая точка входа, потому что путей, которым лужа узнаёт про огонь, несколько, а
     * правило проверки должно быть одно:
     * <ul>
     *   <li>{@code neighborChanged} — огонь поставили рядом, он разросся до лужи или
     *       подтекла лава;</li>
     *   <li>тик блока, который планирует его постановка — лужу только что поставили (разлив
     *       из ведра, падение снаряда), а огонь рядом уже стоял и сам по себе не меняется, а
     *       значит и уведомления не шлёт. Без этой проверки ведро напалма, вылитое к костру,
     *       могло бы не загореться вовсе;</li>
     *   <li>перехват {@code spreadTo} у жидкости — растекание от горящей лужи. Вызывается
     *       сразу после постановки блока, а не отдельным заданием, и в этом вся разница:
     *       растекание идёт в тике жидкостей, а клиенту состояние уходит позже, в том же
     *       тике, — обе правки попадают в одну отправку. Проверка, отложенная даже на один
     *       тик, успела бы уйти клиенту отдельным пакетом, и игрок увидел бы мелькание;</li>
     *   <li>случайный тик — последняя страховка на случай, если не пришло ни то,
     *       ни другое.</li>
     * </ul>
     */
    public static void onIgnitionCheck(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof CbcGcReactiveAgentBlock block)) {
            return;
        }
        Reaction reaction = REACTIONS.get(block.agentKey());
        if (reaction == null) {
            return;
        }
        if (reaction == Reaction.DETONATE) {
            if (isNearIgnitionSource(level, pos) || touchesBurningNapalm(level, pos)) {
                scheduleDetonation(level, pos);
            }
            return;
        }
        if (reaction == Reaction.DETONATE_ON_DISTURB) {
            // Только нагрев, а не излучение: факел рядом ацетонпероксид не берёт, блок огня
            // вплотную или сверху берёт. Разница с DETONATE ровно в этом одном условии.
            if (touchesFlame(level, pos) || touchesBurningNapalm(level, pos)) {
                scheduleDetonation(level, pos);
            }
            return;
        }
        if (!state.getValue(CbcGcReactiveAgentBlock.BURNING)
            && (isNearIgnitionSource(level, pos) || touchesBurningNeighbour(level, pos, block.agentKey()))) {
            ignite(level, pos, state);
        }
    }

    /**
     * Кто-то задел вещество, которое взрывается от прикосновения.
     *
     * <p>Единственный повод, которого нет у {@link #onIgnitionCheck}, и появление которого
     * целиком меняет ацетонпероксид: он реагирует не на то, что горит рядом, а на то, что
     * к нему подошли. Проверяются ноги и блок на уровне головы, потому что сущность
     * занимает оба, а не один: в лужу можно войти по щиколотку, а можно оказаться на
     * палубе над ней, и второе ничем не отличается от первого.
     *
     * <p>Любая сущность, а не только живые: на тике ходят и стрелы, и броски, и падающие
     * тела, а для вещества, взрывающегося от толчка, разницы между ними нет. Проверяет
     * это {@link CbcGcCwaContactHandler}, до наложения вещества, — и порядок здесь важен:
     * подорвавшееся вещество не должно успеть пропитать того, кто его потревожил.
     */
    public static void onEntityDisturbance(ServerLevel level, Entity entity) {
        var positions=new LinkedHashSet<BlockPos>();
        for(var point:List.of(entity.position(),entity.position().add(0,1,0)))positions.addAll(CbcGcFluidSpace.positions(level,point));
        for (BlockPos pos : positions) {
            if(!level.hasChunkAt(pos))continue;
            BlockState state = level.getBlockState(pos);
            if (isReactive(state, ACETONE_PEROXIDE_KEY)) {
                scheduleDetonation(level, pos);
                return;
            }
        }
    }

    /**
     * Пламя вплотную к веществу: блок огня или лавы в одной из 26 позиций вокруг.
     *
     * <p>Отдельный метод от {@link #isNearIgnitionSource} не для экономии, а потому что
     * это другой вопрос. «Рядом горит» включает факел, свечу и костёр — то есть всё, что
     * светит жаром. «Вплотную горит» — только то, что занимает соседний блок и потому
     * действительно нагревает, а не облучает. Ацетонпероксид на второе реагирует, на
     * первое нет.
     */
    private static boolean touchesFlame(BlockGetter level, BlockPos pos) {
        for (BlockPos offset : NEIGHBOUR_OFFSETS) {
            if (FLAME_CONTACT.contains(level.getBlockState(pos.offset(offset)).getBlock())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Рядом горит такое же вещество.
     *
     * <p>Это второй, независимый от внешнего огня повод загореться, и без него механика
     * рассыпалась на живом мире: огонь распространялся один раз, в момент поджога, обходом
     * связанных блоков. Лужа загоралась целиком — но только та её часть, которая уже
     * существовала на тот момент.
     *
     * <p>Дальше начиналось то, что игрок и описывал: стоит рядом костёр, игрок льёт напалм,
     * костёр ломается, и на его месте оказывается свежий холодный напалм. Снаружи он стоит
     * вплотную к горящему блоку, но поджигать его уже нечем: костра больше нет, а лужа
     * давно прошла своё распространение. Получалось ровно то, что видно в игре, — рядом
     * горит, а соприкасается, и не загорается.
     *
     * <p>Физика здесь простая и настоящая: горящий напалм и свежий напалм — это один и тот
     * же состав, и подтекающая к пламени лужа вспыхивает сама, без всякого спички. Поэтому
     * проверка симметрична: не важно, с какой стороны пришёл огонь, важно, что он вплотную.
     * Зажигание горящего блока изнутри безопаснее, чем кажется, — новые блоки
     * {@link #spreadFlame} зажжёт от него, то есть дыра закрывается целиком, а не на том
     * блоке, где заметили.
     *
     * <p>Тот же случай закрывает и подтекание лавы: лава успевает дойти и сгореть, а напалм
     * подползти следом, и без этой проверки он застыл бы холодным.
     */
    private static boolean touchesBurningNeighbour(BlockGetter level, BlockPos pos, String agentKey) {
        for (BlockPos offset : NEIGHBOUR_OFFSETS) {
            BlockState neighbour = level.getBlockState(pos.offset(offset));
            if (isReactive(neighbour, agentKey) && neighbour.getValue(CbcGcReactiveAgentBlock.BURNING)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Рядом вплотную горящий напалм.
     *
     * <p>Отдельная проверка, потому что {@link Reaction#DETONATE} смотрит не на своё
     * вещество, а на напалм: раскалённое масло, разлитое поверх нитроглицерина, поджигает
     * его безо всякого постороннего огня. Взрыв-то происходит уже от соприкосновения двух
     * веществ — ни спички, ни костра, ни искры для этого не нужно.
     *
     * <p>Своя проверка на каждый {@link Reaction#DETONATE} не годится по той же причине,
     * по которой не годится общий список {@link #IGNITION_SOURCES}: напалм в нём был бы
     * и поводом поджечь нитроглицерин, и обычным источником огня для всего подряд, а это
     * разные вещи.
     */
    private static boolean touchesBurningNapalm(BlockGetter level, BlockPos pos) {
        return touchesBurningNeighbour(level, pos, NAPALM_KEY);
    }

    /**
     * Стоит ли сущность прямо в горящем напалме.
     *
     * <p>Проверяются ноги и два блока над головой: в лужу можно зайти по щиколотку, а
     * оказаться на палубе над лужей — вполне можно, и оба случая одинаково означают, что
     * под ногами горит.
     *
     * <p>Отдельный метод, потому что этот вопрос задают три разные проверки, и все три
     * должны отвечать одинаково: напалм на сущности (следует ли носить холодный или
     * горячий), огнестойкость (работает ли она вообще, пока под ногами горит) и
     * нитроглицерин на сущности (не подожжёт ли он от масла под ногами). Расхождение
     * хотя бы в одной из них означало бы, что «облит холодным напалмом» и «стоит в
     * горящем напалме» — разные вещи, а это не так.
     */
    public static boolean isInBurningNapalm(BlockGetter level, Entity entity) {
        BlockPos feet = entity.blockPosition();
        return isBurningAt(level, feet, NAPALM_KEY)
            || isBurningAt(level, feet.above(), NAPALM_KEY)
            || isBurningAt(level, feet.above(2), NAPALM_KEY);
    }

    /**
     * Случайный тик блока: подстраховка и рост пожара.
     *
     * <p>Подстраховка нужна для случаев, когда ни {@code neighborChanged}, ни {@code onPlace}
     * не отработали: например, лава подтекла к луже сбоку и встала вплотную без обновления.
     * Случайный тик у лужи редок (три блока из 4096 за тик), но лужа никуда не денется, а
     * огонь либо придёт, либо нет. Проверка на огонь не дублируется, а зовёт ту же
     * {@link #onIgnitionCheck}: правило проверки должно быть одно, иначе пути разъедутся.
     */
    public static void onBlockRandomTick(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (!(state.getBlock() instanceof CbcGcReactiveAgentBlock block)) {
            return;
        }
        if (REACTIONS.get(block.agentKey()) == null) {
            return;
        }
        onIgnitionCheck(level, pos, state);
        if (!state.getValue(CbcGcReactiveAgentBlock.BURNING)) {
            return;
        }
        // Горящая лужа поджигает то, что к ней притекло уже после поджога. Раз в шестнадцать
        // тиков, а не каждый: гореть должна вся лужа сразу (это делает spreadFlame), а вот
        // догонять её по каплям нужно редко, иначе пожар полз бы по всей карте.
        if (random.nextInt(16) != 0) {
            return;
        }
        // Догоняет не только вещество, но и всё горючее: TNT, заряды и картриджи,
        // снаряды, дерево. Стоило появиться вплотную к уже горящей луже — загорается.
        igniteNeighbours(level, pos);
    }

    /**
     * Взрыв задел вещество, которое от взрыва и лопается, — подрывает его.
     *
     * <p>Это и нитроглицерин, и ацетонпероксид: оба отзываются на чужой взрыв, хотя
     * по-разному. Нитроглицерину взрыв не нужен, но волна дошла — значит, дошла.
     * Ацетонпероксиду даже не нужно, чтобы до него дошла волна: его разрушает ударная
     * волна сама по себе, то есть ровно то же условие. Различаются они не поводом, а
     * тем, что у ацетонпероксида есть ещё и повод, которого у нитроглицерина нет
     * вовсе: прикосновение, см. {@link #onEntityDisturbance}.
     *
     * <p>Собственная детонация проходит сюда же, поэтому цепочка тянется сама: выстрел
     * по луже подрывает первые блоки, их взрывы — следующие, и так до края. Рекурсии не
     * будет, потому что подрываемый блок убирается из мира раньше собственного взрыва,
     * и следующая волна его уже не найдёт.
     *
     * <p>Ищется шар радиуса взрыва, а не список разрушенных блоков. Причина в
     * {@code CbcGcAgentBlock#EXPLOSION_RESISTANCE}: луч {@code Explosion#explode()} на
     * такой луже гаснет, и в списке разрушенного её не было бы вовсе — а от того,
     * что вещество специально сделано неуничтожимым, разумеется, не перестаёт зависеть от
     * того, что до него дошла волна.
     */
    public static void onExplosion(ServerLevel level, Explosion explosion) {
        float radius = explosion.radius();
        int reach = Mth.ceil(radius);
        if (reach <= 0) {
            return;
        }
        Vec3 centre = explosion.center();
        int cx = Mth.floor(centre.x);
        int cy = Mth.floor(centre.y);
        int cz = Mth.floor(centre.z);

        LinkedHashSet<BlockPos> found = null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // Столбцы идут снаружи внутрь, потому что загруженность чанка от высоты не зависит:
        // при радиусе 4 проверка загруженности делается 81 раз, а не 729.
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                cursor.set(cx + dx, cy, cz + dz);
                if (!level.isLoaded(cursor)) {
                    // Иначе getBlockState подгрузил бы чужой чанк взрывом у самой границы мира
                    continue;
                }
                for (int dy = -reach; dy <= reach; dy++) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius) {
                        continue;
                    }
                    cursor.set(cx + dx, cy + dy, cz + dz);
                    if (explodesOnExplosion(level.getBlockState(cursor))) {
                        if (found == null) {
                            found = new LinkedHashSet<>();
                        }
                        found.add(cursor.immutable());
                    }
                }
            }
        }
        if (found != null) {
            scheduleBurst(level, found);
        }
    }

    /**
     * Поджигает лужу и всё, что с ней слито.
     *
     * <p>«Вспыхивает вся жидкость», а не только тот блок, к которому подошёл огонь: напалм
     * горит сам по себе, ему не нужно обогревать каждый блок по отдельности. Поэтому
     * зажигание идёт обходом в ширину по связанным блокам того же вещества.
     */
    private static void ignite(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getValue(CbcGcReactiveAgentBlock.BURNING)) {
            level.setBlock(pos, state.setValue(CbcGcReactiveAgentBlock.BURNING, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5F, 1.5F);
            // Именно в этот момент: лужа только что вспыхнула, и то, что стояло вплотную,
            // загорается вместе с ней. Повторно поджигать уже горящий блок незачем, а
            // повторно тронуть пороховой заряд — значит подорвать его второй раз.
            igniteNeighbours(level, pos);
        }
        spreadFlame(level, pos, ((CbcGcReactiveAgentBlock) state.getBlock()).agentKey());
    }

    /**
     * Поджигает всё, к чему горящая лужа примыкает вплотную.
     *
     * <p>Горящий напалм — это открытое пламя, а не свеча: он поджигает всё, чего касается.
     * {@link #spreadFlame} догоняет только такое же вещество, а поджигать нужно ещё и то,
     * что горит или взрывается: дерево, ванильный TNT, пороховые заряды и картриджи
     * Create: Big Cannons, поставленные снаряды, нитроглицерин.
     *
     * <p>Способ поджога — не наш, а ровно тот, которым пользуется ванильный огонь:
     * {@code BlockState#onCaughtFire}. В этом и весь смысл: пороховой заряд и картридж
     * переопределяют его сами и уходят в свой штатный подрыв, TNT — в свой штатный
     * {@code PrimedTnt}. Своего обработчика у CBC не нужно и не полезно: он повторил бы
     * модель CBC, а при её смене разошёлся бы с ней.
     *
     * <p>TNT и пороховый заряд воспламеняются здесь напрямую, а не через подведённый огонь.
     * Оба объявлены горючими — TNT со шансом 15 из 100, то есть воспламеняется сразу, — и
     * через огонь они сработали бы, но через пару тиков огня. Напалм же липнет к ним
     * вплотную и жара даёт больше, чем нужно для фитиля, а лишние два тика ожидания
     * не дают ничего, кроме ощущения, что не сработало.
     *
     * <p>Обычное горючее — дерево, солома, ткань — наоборот получает настоящий ванильный
     * огонь: напалм не «подпаливает» дерево, а зажигает его по-настоящему, и дальше оно
     * горит само по правилам игры. Огонь ставится только в пустую клетку: блок вещества
     * заменяемый, и в него огонь поставить можно было бы, а нельзя — иначе лужа, которая
     * не должна никуда деваться, втянула бы в себя пламя и пропала.
     */
    private static void igniteNeighbours(ServerLevel level, BlockPos origin) {
        for (Direction direction : Direction.values()) {
            BlockPos next = origin.relative(direction);
            BlockState neighbour = level.getBlockState(next);
            if (neighbour.isAir()) {
                continue;
            }
            if (neighbour.getBlock() instanceof CbcGcReactiveAgentBlock block
                && REACTIONS.get(block.agentKey()) != null) {
                Reaction reaction = REACTIONS.get(block.agentKey());
                if (reaction == Reaction.BURN) {
                    ignite(level, next, neighbour);
                } else {
                    scheduleDetonation(level, next);
                }
                return;
            }
            if (neighbour.is(Blocks.TNT)) {
                // TNTBlock#onCaughtFire сам выпускает PrimedTnt, но блок не убирает:
                // убирают все, кто его зовёт. Своих callers в ванилле два — огонь и кремень с
                // огнивом, — и оба снимают блок сами. Без этого лужа подожжёт TNT дважды
                // и оставит стоять уже ненужный блок.
                neighbour.onCaughtFire(level, next, direction.getOpposite(), null);
                level.removeBlock(next, false);
                return;
            }
            if (neighbour.getBlock() instanceof BigCannonPropellantBlock) {
                neighbour.onCaughtFire(level, next, direction.getOpposite(), null);
                return;
            }
            if (neighbour.getBlock() instanceof FuzedProjectileBlock<?, ?> shell) {
                shell.detonateProjectileOnTheSpot(level, next, neighbour, direction.getOpposite());
                return;
            }
            if (neighbour.isFlammable(level, next, direction.getOpposite())
                && lightFireBeside(level, next, direction)) {
                return;
            }
        }
    }

    /**
     * Ставит настоящий огонь вплотную к горючему блоку.
     *
     * <p>Сначала сверху: огонь на блоке — это то, как он горит в игре, и сверху он ещё и
     * заденет всё, что лежит уровнем выше. Если сверху нельзя — с той стороны, откуда
     * пришёл жар. Куда огонь встать не может, там его не будет: огонь без опоры гаснет, а
     * лужа, под которой пусто, тем более.
     */
    private static boolean lightFireBeside(ServerLevel level, BlockPos flammable, Direction towardsFire) {
        BlockState fire = Blocks.FIRE.defaultBlockState();
        BlockPos above = flammable.above();
        if (level.getBlockState(above).isAir() && fire.canSurvive(level, above)) {
            level.setBlockAndUpdate(above, fire);
            return true;
        }
        BlockPos side = flammable.relative(towardsFire);
        if (level.getBlockState(side).isAir() && fire.canSurvive(level, side)) {
            level.setBlockAndUpdate(side, fire);
            return true;
        }
        return false;
    }

    /**
     * Зажигает все связанные блоки того же вещества, начиная с {@code origin}.
     *
     * <p>Обход в ширину, а не по радиусу: связность важнее расстояния. Лужа в форме буквы
     * «Г» от поджога в углу загорается вся, и лужа, разлитая по ступеням лестницы, — тоже,
     * хотя её крайние точки далеко друг от друга.
     */
    private static void spreadFlame(ServerLevel level, BlockPos origin, String agentKey) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin.immutable());

        int budget = FLAME_SPREAD_BUDGET;
        while (!queue.isEmpty() && budget-- > 0) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!isReactive(state, agentKey)) {
                continue;
            }
            if (!state.getValue(CbcGcReactiveAgentBlock.BURNING)) {
                level.setBlock(pos, state.setValue(CbcGcReactiveAgentBlock.BURNING, true), Block.UPDATE_ALL);
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
    }

    /**
     * Есть ли открытое пламя вплотную.
     *
     * <p>Проверяются шесть сторон и блок сверху. Сверху — обязательно: огонь ставится
     * <i>на</i> блок, а не рядом с ним, и без этой проверки напалм, подожжённый
     * костром, стоящим на полу рядом, не вспыхнул бы, хотя костёр горит ровно на его
     * уровне.
     *
     * <p>Метод общий и для луж, и для сущностей: «вплотную горит» — одно и то же правило
     * для масла под ногами и для масла на одежде, а расходиться оно не должно. Отдельно
     * от {@link #touchesBurningNapalm}, потому что раскалённое масло — не открытое пламя:
     * оно поджигает нитроглицерин соприкосновением, но не является источником огня ни для
     * чего прочего.
     */
    public static boolean isNearIgnitionSource(BlockGetter level, BlockPos pos) {
        for (BlockPos offset : NEIGHBOUR_OFFSETS) {
            if (IGNITION_SOURCES.contains(level.getBlockState(pos.offset(offset)).getBlock())) {
                return true;
            }
        }
        return false;
    }

    /** Ставит одну лужу в очередь на подрыв. */
    private static void scheduleDetonation(ServerLevel level, BlockPos pos) {
        LinkedHashSet<BlockPos> single = new LinkedHashSet<>();
        single.add(pos);
        scheduleBurst(level, single);
    }

    /**
     * Подрывает найденное нитроглицерин, но не всё сразу: не больше
     * {@link #DETONATIONS_PER_TICK} взрывов за тик, остальное — следующим тиком.
     *
     * <p>Рекурсивная переноска в очередь вместо одной задачи на всю пачку: если бы задача
     * была одна, то подрыв тысячи блоков нитроглицерина случился бы в одном тике и повис
     * бы игру на несколько секунд.
     */
    private static void scheduleBurst(ServerLevel level, LinkedHashSet<BlockPos> pending) {
        var owners=new java.util.HashMap<BlockPos,java.util.UUID>();
        for(var pos:pending)owners.put(pos,net.mcreator.cbcgc.bio.CbcGcBioSpace.owner(level,pos));
        scheduleBurst(level,pending,owners);
    }
    private static void scheduleBurst(ServerLevel level,LinkedHashSet<BlockPos> pending,java.util.Map<BlockPos,java.util.UUID> owners) {
        CbcGcMod.queueServerWork(1, () -> {
            int budget = DETONATIONS_PER_TICK;
            Iterator<BlockPos> it = pending.iterator();
            while (it.hasNext() && budget-- > 0) {
                BlockPos pos = it.next();
                it.remove();
                if(java.util.Objects.equals(owners.get(pos),net.mcreator.cbcgc.bio.CbcGcBioSpace.owner(level,pos)))detonate(level, pos);
            }
            if (!pending.isEmpty()) {
                scheduleBurst(level, pending,owners);
            }
        });
    }

    /**
     * Подрыв одной лужи вещества, которое на подрыв и пошло.
     *
     * <p>Блок убирается <b>до</b> взрыва, и это не оптимизация, а условие завершимости:
     * {@code ExplosionEvent.Detonate} приходит и от собственного взрыва, и без удаления
     * блока волна нашла бы его снова — цепочка не кончилась бы никогда.
     *
     * <p>Стены рядом бьёт по-настоящему: {@code ExplosionInteraction.BLOCK} уважает
     * сопротивление блоков взрыву, поэтому броня, бедрок и сами лужи вещества переживут
     * подрыв, а дерево и камень — нет.
     */
    private static void detonate(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CbcGcReactiveAgentBlock block)) {
            // Снесли чужой волной, собрали ведром, либо это был уже другой мир — молча вычёркиваем
            return;
        }
        if (!detonates(block.agentKey())) {
            return;
        }
        var center=net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,pos.getCenter());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.explode(null, center.x, center.y, center.z,
            puddlePower(block.agentKey()), Level.ExplosionInteraction.BLOCK);
    }

    /**
     * Мощность подрыва одного блока вещества — лужи под ногами либо заряда в сосуде, в
     * который попали снарядом.
     *
     * <p>Значения лежат в {@link CbcGcConfig} и читаются в момент взрыва, то есть крутятся
     * в одном единственном месте и без перезапуска мира. Проверка на то, что лопаться
     * положено, остаётся у {@link #detonates}: здесь решается только «как сильно», а не
     * «взрывается ли».
     *
     * <p>Ответ по умолчанию — нитроглицерин, потому что список веществ, у которых вообще
     * есть мощность, исчерпывается этими двумя. Добавление третьего потребует дописать
     * сюда ветку, а не молча получить чужую мощность.
     */
    public static float puddlePower(String agentKey) {
        if (ACETONE_PEROXIDE_KEY.equals(agentKey)) {
            return CbcGcConfig.acetonePeroxidePuddlePower();
        }
        return CbcGcConfig.nitroglycerinPuddlePower();
    }

    /**
     * Подрыв лужи от попадания в неё снаряда.
     *
     * <p>Причина отдельного имени рядом с {@link #detonate} не в том, что логика другая, —
     * она та же, — а в том, что повод разный и разная цена ошибки. Огонь зовёт сюда через
     * волну взрыва, где неверный отсев обернётся петлёй, а снаряд зовёт напрямую и должен
     * получить либо подрыв, либо ничего. Проверка {@link #detonates} внутри, поэтому
     * пролететь сквозь лужу напалма можно спокойно: напалм горит, а не лопается.
     */
    public static void detonateFromProjectile(ServerLevel level, BlockPos pos) {
        detonate(level, pos);
    }

    /**
     * Подрыв вещества, которое сидит в закрытом сосуде, — в баке Create или в нашей чаше.
     *
     * <p>Сосуд при этом остаётся на месте. Он сделан из толстого железа и должен пережить
     * подрыв собственного содержимого, а уничтожение стопки баков пришлось бы писать уже
     * на стороне Create, чего делать нельзя. Взрыв при этом настоящий:
     * {@code ExplosionInteraction.BLOCK} бьёт по стенам так, как и положено.
     *
     * <p>Мощность берётся та же, что и у одного блока лужи: счёт идёт не на объём бака, а
     * на то, что веществом оно и есть, и назначение этого числа от этого не меняется.
     */
    public static void detonateCharge(ServerLevel level, BlockPos pos, String agentKey) {
        if (!detonates(agentKey)) {
            return;
        }
        var center=net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,pos.getCenter());
        level.explode(null, center.x, center.y, center.z,
            puddlePower(agentKey), Level.ExplosionInteraction.BLOCK);
    }

    /**
     * Вещество, которое лопается от чужого взрыва.
     *
     * <p>Отдельное имя, а не сравнение {@code reaction == DETONATE} в трёх местах,
     * потому что таких мест теперь три: обход шара взрыва, подрыв и проверка того, что
     * вообще реагирует. Пока реакций три, но «взрывается от взрыва» — это признак, а не
     * значение, и перечисление значений рано или поздно становится перечислением
     * признаков с одним забытым элементом.
     */
    private static boolean explodesOnExplosion(BlockState state) {
        if (!(state.getBlock() instanceof CbcGcReactiveAgentBlock block)) {
            return false;
        }
        Reaction reaction = REACTIONS.get(block.agentKey());
        return reaction == Reaction.DETONATE || reaction == Reaction.DETONATE_ON_DISTURB;
    }

    private CbcGcIgnitionReactions() {
    }
}
