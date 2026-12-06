package net.mcreator.cbcgc.gasmask;

import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Дробный расход воздуха баллона: «милли-воздух».
 *
 * <h2>Зачем нужен аккумулятор</h2>
 * <p>Единица воздуха Create — это одна секунда дыхания, и {@code BacktankUtil.consumeAir}
 * умеет списывать только целые единицы. Наши проверки срабатывают не раз в секунду, а раз в
 * тик или раз в период скана облака, и нужный расход — дробный:
 * <ul>
 *   <li>медный водолазный сет в облаке — 5 воздуха в секунду (задокументированный расход
 *       ×5 от подводного);</li>
 *   <li>S.E.V.A. в облаке — 1.5 воздуха в секунду: полный баллон (900) — ровно десять
 *       минут.</li>
 * </ul>
 * Раньше списание шло целыми {@code расход × длительность скана} сразу и за 10-тиковый
 * проход снимало 50 единиц — по сто в секунду, и полный баллон улетал за девять секунд
 * вместо документированных трёх минут. Теперь тики копятся в {@link #PENDING} как
 * милли-единицы, и наружу уходят только целые.
 *
 * <h2>Чистка</h2>
 * <p>Остаток меньше одной милли-секунды живёт в памяти сервера и теряется при падении —
 * это не больше сотой секунды ресурса. При выходе игрока накопитель стирается вместе с
 * меткой времени {@link #LAST_USE}.
 */
public final class CbcGcBacktankAir {

    /** Сколько милли-единиц в одной единице воздуха. */
    public static final int MILLI_PER_AIR = 1000;

    /** Тиков в секунде: единица воздуха Create — это секунда дыхания. */
    public static final int TICKS_PER_SECOND = 20;

    /**
     * Медь в облаке: 5 воздуха в секунду — задокументированный расход ×5 от подводного
     * (под водой Create сам списывает 1 в секунду).
     */
    public static final int DIVING_MILLI_PER_TICK = 250;

    /** S.E.V.A. в облаке: 1.5 воздуха в секунду — 900 воздуха это ровно десять минут. */
    public static final int SEVA_MILLI_PER_TICK = 75;

    private static final Map<UUID, Integer> PENDING = new HashMap<>();
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();
    private static final Map<UUID, Long> LAST_DRAIN = new HashMap<>();

    /**
     * Сколько тиков «простоя» максимум засчитывается при возобновлении расхода.
     * Игрок вышел из облака на минуту и вернулся — эта минута не должна списываться.
     */
    private static final int MAX_PASSIVE_STEP_TICKS = TICKS_PER_SECOND;

    private CbcGcBacktankAir() {
    }

    /**
     * Сколько секунд дышит полный баллон при таком темпе расхода.
     *
     * <p>Чистая функция: проверяется JUnit-тестом. Для меди с 900 воздуха это 180 секунд
     * (три минуты), для S.E.V.A. — 600 (десять).
     */
    public static int secondsForFullTank(int milliPerTick, int maxAir) {
        // maxAir * MILLI_PER_AIR милли-единиц / (milliPerTick * TICKS_PER_SECOND) в секунду
        return Math.round((float) maxAir * MILLI_PER_AIR
                / (milliPerTick * TICKS_PER_SECOND));
    }

    /**
     * Сколько секунд реального дыхания осталось в баллоне при данном запасе и темпе.
     *
     * <p>Округление вниз: доля секунды на плашке не должна выглядеть целой секундой.
     * Полный баллон S.E.V.A. (900) даёт ровно 600 секунд, медный — 180.
     */
    public static int secondsForAir(int air, int milliPerTick) {
        return Math.max(0, air) * MILLI_PER_AIR / (milliPerTick * TICKS_PER_SECOND);
    }

    /**
     * Списывает воздух за прошедшее воздействие.
     *
     * @param tank          стек баллона: воздух пишется компонентом прямо в него
     * @param exposureTicks сколько тиков длилось воздействие
     * @param milliPerTick  темп расхода в милли-единицах на тик
     */
    public static void consume(LivingEntity entity, ItemStack tank, int exposureTicks,
                               int milliPerTick) {
        UUID id = entity.getUUID();
        LAST_USE.put(id, entity.level().getGameTime());

        int pending = PENDING.merge(id, Math.max(0, exposureTicks) * milliPerTick,
                Integer::sum);
        if (pending < MILLI_PER_AIR) {
            return;
        }
        int whole = pending / MILLI_PER_AIR;
        PENDING.put(id, pending % MILLI_PER_AIR);
        BacktankUtil.consumeAir(entity, tank, whole);
    }

    /**
     * Пассивный расход по реальному времени — для газа и воды.
     *
     * <p>Почему не {@link #consume} с «тиками дозы». Проверка пара приходит раз в
     * {@code exposureIntervalTicks} тиков, а доза внутри проверки масштабируется
     * концентрацией. Для фильтра это верно, для воздуха — нет: костюм тратит запас всё
     * время, пока человек в облаке, независимо от густоты облака и числа веществ в
     * ячейке. Поэтому воздух списывается по разнице игрового времени с прошлого вызова:
     * десятитиковый скан — 10 тиков расхода, второй агент в той же ячейке — ноль,
     * событие дыхания каждый тик — 1 тик. Газ и вода делят один счётчик и не удваивают
     * расход, когда игрок одновременно под водой и в облаке.
     */
    public static void consumePassive(LivingEntity entity, ItemStack tank, int milliPerTick) {
        UUID id = entity.getUUID();
        long now = entity.level().getGameTime();
        Long last = LAST_DRAIN.put(id, now);
        if (last == null) {
            // Первый контакт: только запоминаем время, ещё ничего не тратим.
            return;
        }
        long elapsed = now - last;
        if (elapsed <= 0) {
            return;
        }
        consume(entity, tank, (int) Math.min(elapsed, MAX_PASSIVE_STEP_TICKS), milliPerTick);
    }

    /**
     * Дышал ли игрок из баллона недавно — для HUD с запасом воздуха.
     *
     * @param graceTicks сколько тиков после последнего использования ещё считать
     *                   «дышит»: скан газа приходит раз в десять тиков, и без запаса
     *                   плашка мигала бы между сканами
     */
    public static boolean usedRecently(LivingEntity entity, long now, long graceTicks) {
        Long lastUse = LAST_USE.get(entity.getUUID());
        return lastUse != null && now - lastUse <= graceTicks;
    }

    /** Остаток накопителя: для тестов и отладки. */
    public static int pendingMilli(UUID id) {
        return PENDING.getOrDefault(id, 0);
    }

    /** Забывает игрока: вызывается при его выходе с сервера. */
    public static void forget(UUID id) {
        PENDING.remove(id);
        LAST_USE.remove(id);
        LAST_DRAIN.remove(id);
    }
}
