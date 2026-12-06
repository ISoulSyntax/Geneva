package net.mcreator.cbcgc.potion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions;

/**
 * Облит горящим напалмом.
 *
 * <p>Отдельный эффект от {@link NapalmSoakedMobEffect} не ради украшения, а потому что
 * вещества два разных: холодное масло липнет и ждёт спички, раскалённое — жжёт. Пока эффект
 * был один, приходилось выбирать: либо холодный напалм обжигает (химически неверно), либо
 * горячий не обжигает вовсе (тоже неверно, причём опаснее — лужа от снаряда оказывалась
 * безвредной ровно настолько, насколько должна была быть смертельной).
 *
 * <h2>Почему урон свой, а не ванильный огонь</h2>
 * <p>Раньше оба состояния сводились к {@code Entity#igniteForSeconds}, и весь урон шёл
 * ванильным огнём: {@code Entity#baseTick} бьёт {@code minecraft:in_fire} раз в 20 тиков,
 * то есть ровно раз в секунду, а {@code LivingEntity#hurt} наглухо срезает его зельем
 * огнестойкости. Отсюда и было «раз в секунду, и огнестойкость спасает».
 *
 * <p>Здесь урон считает сам эффект, а не огонь:
 * <ul>
 *   <li>период задан точно ({@link #DAMAGE_PERIOD}) и не зависит ни от чужого кода, ни от
 *       того, горит ли ещё на сущности огонь;</li>
 *   <li>пропуск сквозь огнестойкость получается именно 30%, потому что тип урона
 *       {@code cbc_gc:chemical} в тег {@code minecraft:is_fire} не входит и ванильный чек
 *       про него понятия не имеет — считать приходится здесь;</li>
 *   <li>суммарный темп не удваивается от постороннего огня на сущности.</li>
 * </ul>
 *
 * <h2>Почему удар не толкает</h2>
 * <p>Толчка здесь два, и оба убраны, потому что лужа не должна работать как ветер: из
 * горящего масла нельзя было уйти пешком, а толчок дважды в секунду перебивал бег.
 * <ul>
 *   <li>собственный {@code shove} — 0.22 в случайную сторону и 0.12 вверх. Направление
 *       случайное по кругу, а не «от лужи»: в луже удары идут подряд, и всех их толкало бы в
 *       одну сторону. Метод удалён вместе с обоими полями и импортом {@code Vec3};</li>
 *   <li>ванильный — {@code LivingEntity#hurt} откатывает на 0.4 любой удар, чей источник не
 *       лежит в {@code minecraft:no_knockback}. Раньше {@code cbc_gc:chemical} в теге не был,
 *       так что у напалма выходило 0.4 плюс 0.22, а у всех прочих веществ — один 0.4.</li>
 * </ul>
 * <p>Второй убран тегом, а не кодом: отдачу в 1.21.1 считает сама игра, и единственное честное
 * место, где это выключается, — тег. Правка лежит в
 * {@code data/minecraft/tags/damage_type/no_knockback.json}, подробности в
 * {@link CbcGcDamageTypes}. Огонь по-прежнему оставляет след, частицы и звук, то есть горение
 * читается визуально, а перемещением не управляет.
 *
 * <h2>Почему огнестойкость пропускает 30%, а не всё и не ничего</h2>
 * <p>Зелье огнестойкости в 1.21.1 — не снижение урона, а полная отмена: условие
 * {@code source.is(IS_FIRE) && hasEffect(FIRE_RESISTANCE)} возвращает {@code false} до всех
 * прочих проверок, поэтому «пробить наполовину» тегом {@code BYPASSES_EFFECTS} нельзя — он
 * читается позже и на этот чек не влияет. Единственная честная точка, где решается судьба
 * такого удара, — {@link #applyEffectTick}: там и бросается жребий.
 *
 * <p>Одно исключение: пока сущность <em>стоит в горящем напалме</em>, защиты нет вовсе, см.
 * {@link #isInBurningNapalm}. Масло под ногами ещё горит, а огнестойкость — защита от огня,
 * которого здесь нет: напалм под ногами горит не минуту, а пока его не зальют.
 *
 * <h2>Почему на сущность не ставится настоящий огонь</h2>
 * <p>Гореть ей визуально надо, а {@code setRemainingFireTicks} нельзя: у {@code in_fire}
 * собственный урон раз в 20 тиков, он сложился бы с уроном эффекта, и заявленные «два раза в
 * секунду» перестали бы быть правдой. К тому же {@code Entity#baseTick} гасит огонь в любой
 * неванильной жидкости, а напалм именно такая жидкость, — огонь на стоящем в луже всё
 * равно погас бы на следующем тике. Пламя поэтому рисуется частицами, а след на земле
 * ставится блоком огня, а не флагом «сущность горит».
 */
public class NapalmBurningMobEffect extends MobEffect {

    /** Урон за один тик горения. Ровно столько же, сколько ванильный огонь даёт за секунду. */
    private static final float DAMAGE = 1.0F;

    /**
     * Тиков между тиками урона: 20 тиков — раз в секунду, 10 — дважды в секунду.
     *
     * <p>Считается от оставшейся длительности, а не от счётчика тиков сущности: эффект
     * накладывается на разное число тиков, и счётчик сдвинул бы всю серию ударов
     * относительно момента наложения. Длительность убывает на единицу за тик, поэтому
     * остаток от деления на период даёт ровно два удара в секунду на всей длительности.
     */
    private static final int DAMAGE_PERIOD = 10;

    /** Доля тиков урона, проходящих сквозь зелье огнестойкости. */
    private static final float FIRE_RESISTANCE_PIERCE_CHANCE = 0.30F;

    /** Частиц пламени на выброс у корпуса и на язык над головой. */
    private static final int FLAME_BURST = 6;
    private static final int FLAME_TONGUE = 3;
    /** Шанс оставить горящий след на блоке под ногами, раз за тик урона. */
    private static final float TRAIL_CHANCE = 0.5F;

    /** Шанс потрескивания, чтобы звук не играл двумя тиками подряд. */
    private static final float CRACKLE_CHANCE = 0.25F;

    public NapalmBurningMobEffect() {
        // В 1.21.1 конструктор принимает (MobEffectCategory, int color)
        super(MobEffectCategory.HARMFUL, 0xFF6A18);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % DAMAGE_PERIOD == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return true;
        }

        showFlames(level, entity);
        leaveTrail(level, entity);

        // Как у яда: не добивать. Иначе эффект, который должен обжечь, ещё и упирал бы жертву
        // в ноль здоровья, не давая ей ни вылечиться, ни выбежать из лужи.
        if (entity.getHealth() <= 1.0F) {
            return true;
        }

        if (isBlockedByFireResistance(entity, level.random)) {
            return true;
        }

        entity.hurt(CbcGcDamageTypes.chemical(level), DAMAGE);
        return true;
    }

    /**
     * Съел ли удар зелье огнестойкости.
     *
     * <p>Пока сущность стоит в горящем напалме, жребий не бросается вовсе: урон идёт всегда.
     * Вне лужи — на одежде, на броне, сразу после выхода — шанс остаётся: масло уже впиталось,
     * и его остаток действительно можно не доводить до ожога.
     */
    private static boolean isBlockedByFireResistance(LivingEntity entity, RandomSource random) {
        if (!entity.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return false;
        }
        if (isInBurningNapalm(entity.level(), entity)) {
            return false;
        }
        return !piercesFireResistance(random);
    }

    /** Бросок тридцати процентов. */
    private static boolean piercesFireResistance(RandomSource random) {
        return random.nextFloat() < FIRE_RESISTANCE_PIERCE_CHANCE;
    }

    /**
     * Горит ли прямо сейчас сущность под ногами.
     *
     * <p>Вопрос задают три проверки, и ответ у всех должен быть один: носить холодный или
     * горячий напалм, работает ли огнестойкость и подожжёт ли промокшего нитроглицерином
     * масло под ногами. Общая проверка живёт в {@link CbcGcIgnitionReactions}, здесь только
     * вызывается.
     */
    private static boolean isInBurningNapalm(Level level, LivingEntity entity) {
        return CbcGcIgnitionReactions.isInBurningNapalm(level, entity);
    }

    /**
     * Картинка горения.
     *
     * <p>Три выброса вместо одного намеренно: у корпуса, язык пламени над головой и дым
     * сверху. Один выброс в центр читался как «частицы вокруг игрока», а горение идёт снизу
     * вверх, от пролитого масла. Дым сверху — тоже по существу: горящее масло дымит сильнее,
     * чем дерево, и без него пламя выглядит как костёр, а не как напалм.
     */
    private static void showFlames(ServerLevel level, LivingEntity entity) {
        level.sendParticles(ParticleTypes.FLAME,
            entity.getX(), entity.getY() + 0.3, entity.getZ(),
            FLAME_BURST, 0.3, 0.25, 0.3, 0.02);

        level.sendParticles(ParticleTypes.FLAME,
            entity.getX(), entity.getY() + 0.95, entity.getZ(),
            FLAME_TONGUE, 0.2, 0.1, 0.2, 0.01);

        level.sendParticles(ParticleTypes.LARGE_SMOKE,
            entity.getX(), entity.getY() + 1.15, entity.getZ(),
            1, 0.15, 0.1, 0.15, 0.01);

        if (entity.getRandom().nextFloat() < CRACKLE_CHANCE) {
            level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_AMBIENT,
                SoundSource.PLAYERS, 0.25F, 0.9F + entity.getRandom().nextFloat() * 0.3F);
        }
    }

    /**
     * След огня под ногами.
     *
     * <p>Огонь ставится в блок, который сущность занимает, а не в тот, на котором стоит:
     * стоящий игрок занимает воздух над полом, и огонь появляется ровно там, где он бежит.
     * Блок под ногами не трогается — там может быть что угодно, и сжигать его было бы уже не
     * «напалм оставляет след», а отдельная механика поджога.
     *
     * <p>Ставится не на каждом тике урона: {@link #TRAIL_CHANCE} даёт примерно один блок из
     * двух. Сплошной стеной не выходит — игрок бежит быстрее, чем два раза в секунду успевает
     * пройти блок, и огонь успевал бы вырасти в сплошную полосу.
     *
     * <p>Возможность гореть проверяется тем же {@code canSurvive}, что и в самом
     * {@code FireBlock}: огонь без опоры под ним гаснет, поэтому над пропастью следа не
     * будет. И только в пустой блок: напалм — блок заменяемый, и огонь, поставленный в лужу,
     * втянул бы её в себя и убил.
     */
    private static void leaveTrail(ServerLevel level, LivingEntity entity) {
        if (entity.getRandom().nextFloat() >= TRAIL_CHANCE) {
            return;
        }
        BlockPos pos = entity.blockPosition();
        BlockState fire = Blocks.FIRE.defaultBlockState();
        if (level.getBlockState(pos).isAir() && fire.canSurvive(level, pos)) {
            level.setBlockAndUpdate(pos, fire);
        }
    }

    @Override
    public void onEffectStarted(LivingEntity entity, int amplifier) {
        // Звук в момент наложения — как у ванильного огня: момент, когда вещество вспыхнуло.
        // Только на сервере: на клиенте эффект накладывается тоже, а звук играет сервер.
        if (entity.level() instanceof ServerLevel level) {
            level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_AMBIENT,
                SoundSource.PLAYERS, 0.6F, 1.1F);
        }
    }
}