package net.mcreator.cbcgc.compat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.function.Predicate;

/**
 * Доступ к curios, изолированный в один класс.
 *
 * <p>Противогаз живёт в curios-слоте {@code head}: так броня-шлем остаётся на голове, а маска
 * надевается поверх. Прямой импорт {@code CuriosApi} в общий код уронил бы мод при отсутствии
 * curios, поэтому все обращения идут сюда, и вызывающий обязан сначала проверить
 * {@code ModList.isLoaded("curios")} — тогда этот класс просто не загрузится.
 */
public final class CbcGcCuriosCompat {

    /** Слот, который CBC сам отводит под противогазы. */
    public static final String HEAD_SLOT = "head";

    /** Слот спины: здесь живёт баллон S.E.V.A. */
    public static final String BACK_SLOT = "back";

    /**
     * Первый подходящий предмет в curios-слоте {@code head}.
     *
     * @return живой стек из инвентаря curios (его можно менять) либо {@link ItemStack#EMPTY}
     */
    public static ItemStack findInHead(LivingEntity entity, Predicate<ItemStack> filter) {
        return CuriosApi.getCuriosInventory(entity)
            .flatMap(inventory -> inventory.getStacksHandler(HEAD_SLOT))
            .map(handler -> firstMatching(handler, filter))
            .orElse(ItemStack.EMPTY);
    }

    /**
     * Записывает изменённый стек обратно в curios.
     *
     * <p>Просто поменять компонент на объекте {@link ItemStack} недостаточно: curios
     * синхронизирует слот через {@code setStackInSlot}, и без явной записи клиент не увидит
     * ни установленный фильтр, ни его прочность.
     */
    public static void storeHead(LivingEntity entity, ItemStack stack) {
        CuriosApi.getCuriosInventory(entity)
            .flatMap(inventory -> inventory.getStacksHandler(HEAD_SLOT))
            .ifPresent(handler -> {
                var stacks = handler.getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    if (stacks.getStackInSlot(i) == stack) {
                        stacks.setStackInSlot(i, stack);
                        return;
                    }
                }
            });
    }

    /**
     * Кладёт предмет в первый свободный слот curios {@code head}.
     *
     * @return {@code true}, если место нашлось и предмет положен
     */
    public static boolean putInHead(LivingEntity entity, ItemStack stack) {
        return CuriosApi.getCuriosInventory(entity)
            .flatMap(inventory -> inventory.getStacksHandler(HEAD_SLOT))
            .map(handler -> {
                var stacks = handler.getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    if (stacks.getStackInSlot(i).isEmpty()) {
                        stacks.setStackInSlot(i, stack);
                        return true;
                    }
                }
                return false;
            })
            .orElse(false);
    }

    private static ItemStack firstMatching(ICurioStacksHandler handler, Predicate<ItemStack> filter) {
        var stacks = handler.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            ItemStack stack = stacks.getStackInSlot(i);
            if (!stack.isEmpty() && filter.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Первый подходящий предмет в curios-слоте {@code back}.
     *
     * @return живой стек из инвентаря curios (его можно менять) либо {@link ItemStack#EMPTY}
     */
    public static ItemStack findInBack(LivingEntity entity, Predicate<ItemStack> filter) {
        return CuriosApi.getCuriosInventory(entity)
            .flatMap(inventory -> inventory.getStacksHandler(BACK_SLOT))
            .map(handler -> firstMatching(handler, filter))
            .orElse(ItemStack.EMPTY);
    }

    /**
     * Записывает изменённый стек обратно в curios-слот {@code back}.
     *
     * <p>Та же причина, что и у {@link #storeHead}: без явной записи клиент не увидит
     * изменения компонента воздуха на баллоне.
     */
    public static void storeBack(LivingEntity entity, ItemStack stack) {
        CuriosApi.getCuriosInventory(entity)
            .flatMap(inventory -> inventory.getStacksHandler(BACK_SLOT))
            .ifPresent(handler -> {
                var stacks = handler.getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    if (stacks.getStackInSlot(i) == stack) {
                        stacks.setStackInSlot(i, stack);
                        return;
                    }
                }
            });
    }

    /**
     * Кладёт предмет в первый свободный слот curios {@code back}.
     *
     * @return {@code true}, если место нашлось и предмет положен
     */
    public static boolean putInBack(LivingEntity entity, ItemStack stack) {
        return CuriosApi.getCuriosInventory(entity)
            .flatMap(inventory -> inventory.getStacksHandler(BACK_SLOT))
            .map(handler -> {
                var stacks = handler.getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    if (stacks.getStackInSlot(i).isEmpty()) {
                        stacks.setStackInSlot(i, stack);
                        return true;
                    }
                }
                return false;
            })
            .orElse(false);
    }

    private CbcGcCuriosCompat() {
    }
}
