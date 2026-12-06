package net.mcreator.cbcgc.gasmask;

import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.mcreator.cbcgc.compat.CbcGcCuriosCompat;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * S.E.V.A. — «Special Environmental Ventilation Armor» (рус. «Система Единого
 * Воздушного Аккумулирования»): костюм замкнутого цикла.
 *
 * <h2>Что закрывает костюм</h2>
 * <p>Полный сет (шлем, нагрудник, штаны, ботинки) плюс баллон с воздухом в curios-слоте
 * {@code back} — это герметичный контур. Он закрывает сразу оба пути: и дыхание
 * (все пары, любое вещество), и кожу (кислоты любой глубины погружения, без ограничения
 * «по щиколотку» как у ОЗК). Серная кислота костюм не разъедает.
 *
 * <h2>Почему баллон обязателен</h2>
 * <p>Воздух в контуре не бесконечен: без заряженного баллона в слоте спины защиты нет
 * вообще — ни от пара, ни от контакта. Баллон работает только с нагрудником S.E.V.A.:
 * медный водолазный шлем к нему не подключается. Расход — 1.5 воздуха в секунду,
 * полный баллон (900) — десять минут в облаке, см. {@link CbcGcBacktankAir}.
 *
 * <h2>Горящее</h2>
 * <p>Горящий напалм — это огонь, а не химия: от огня костюм не спасает так же, как не
 * спасает ОЗК.
 *
 * <h2>Проверки и curios</h2>
 * <p>Баллон ищется только в curios-слоте {@code back}; без curios мода сет не собирается в
 * герметичный контур. Методы с явным параметром баллона нужны геймтестам: у зомби в
 * тестах нет curios-слотов, и энд-ту-энд проверяется через них той же логикой, что и в
 * игре.
 */
public final class CbcGcSevaSuit {

    private static final String CURIOS_MODID = "curios";

    private CbcGcSevaSuit() {
    }

    /** Надет ли полный сет S.E.V.A. (без баллона). */
    public static boolean isWearingFullSet(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(CbcGcModItems.SEVA_HELMET.get())
            && entity.getItemBySlot(EquipmentSlot.CHEST).is(CbcGcModItems.SEVA_SUIT.get())
            && entity.getItemBySlot(EquipmentSlot.LEGS).is(CbcGcModItems.SEVA_LEGGINGS.get())
            && entity.getItemBySlot(EquipmentSlot.FEET).is(CbcGcModItems.SEVA_BOOTS.get());
    }

    /** Баллон S.E.V.A. в curios-слоте {@code back}: живой стек либо пустой. */
    public static ItemStack findTank(LivingEntity entity) {
        if (!ModList.get().isLoaded(CURIOS_MODID)) {
            return ItemStack.EMPTY;
        }
        return CbcGcCuriosCompat.findInBack(entity,
            stack -> stack.is(CbcGcModItems.SEVA_TANK.get()));
    }

    /** Записывает изменённый баллон обратно в curios (синхронизация воздуха на клиент). */
    public static void storeTank(LivingEntity entity, ItemStack tank) {
        if (!tank.isEmpty() && ModList.get().isLoaded(CURIOS_MODID)) {
            CbcGcCuriosCompat.storeBack(entity, tank);
        }
    }

    /**
     * Замкнут ли контур: полный сет плюс баллон, в котором ещё есть воздух.
     *
     * <p>Единственная точка решения — и для пара, и для контакта, и для дыхания под
     * водой.
     */
    public static boolean isSealed(LivingEntity entity, ItemStack tank) {
        return isWearingFullSet(entity) && !tank.isEmpty() && BacktankUtil.hasAirRemaining(tank);
    }

    /**
     * Защищает ли костюм дыхание от вещества.
     *
     * <p>Вещество не спрашивается: замкнутый контур с запасом воздуха не фильтрует пар,
     * а дышит своим, поэтому группа вещества не важна. Воздух списывает аккумулятор по
     * реальному времени — см. {@link CbcGcBacktankAir#consumePassive}.
     */
    public static boolean protectsVapor(LivingEntity entity) {
        return protectsVapor(entity, findTank(entity));
    }

    /** Ядро с явным баллоном: тот же замкнутый контур. */
    public static boolean protectsVapor(LivingEntity entity, ItemStack tank) {
        if (!isSealed(entity, tank)) {
            return false;
        }
        CbcGcBacktankAir.consumePassive(entity, tank, CbcGcBacktankAir.SEVA_MILLI_PER_TICK);
        storeTank(entity, tank);
        return true;
    }

    /**
     * То же самое с явным баллоном и тиками — детерминированный путь для геймтестов:
     * у зомби нет curios-слотов, а игровое время в тесте не идёт.
     */
    public static boolean protectsVapor(LivingEntity entity, ItemStack tank, int exposureTicks) {
        if (!isSealed(entity, tank)) {
            return false;
        }
        CbcGcBacktankAir.consume(entity, tank, exposureTicks,
            CbcGcBacktankAir.SEVA_MILLI_PER_TICK);
        storeTank(entity, tank);
        return true;
    }

    /**
     * Защищает ли костюм кожу при погружении в вещество.
     *
     * <p>Глубины нет: в отличие от ОЗК, контур герметичен целиком, и окунуться можно с
     * головой. Воздух за контакт не тратится — его расходует только дыхание. Горящее
     * вещество костюм не закрывает.
     */
    public static boolean protectsFromContact(LivingEntity entity, boolean burning) {
        return protectsFromContact(entity, findTank(entity), burning);
    }

    /** То же самое с явным баллоном: путь для геймтестов. */
    public static boolean protectsFromContact(LivingEntity entity, ItemStack tank, boolean burning) {
        return !burning && isSealed(entity, tank);
    }
}
