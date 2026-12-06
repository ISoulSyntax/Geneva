package net.mcreator.cbcgc.gasmask;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Фильтр, установленный в противогаз.
 *
 * <p>Хранится в самой маске, а не в отдельном слоте: маска — чужой предмет из Create: Big
 * Cannons, и добавить ей поле нельзя, а компонент данных — штатный способ 1.21 хранить
 * состояние на стеке. Внутри лежит целый {@link ItemStack}, чтобы прочность фильтра жила там
 * же, где её показывает полоска, и переживала перезагрузку мира.
 *
 * @param filter стопка фильтра (всегда одна штука); её {@code DAMAGE} — сколько тиков
 *               работы уже израсходовано
 */
public record CbcGcInstalledFilter(ItemStack filter) {

    /**
     * Копия обязательна, и вот почему.
     *
     * <p>{@code ItemStack.copy()} копирует карту компонентов <b>поверхностно</b>: снимок
     * слота, который {@code AbstractContainerMenu} держит для сравнения, делит с живым
     * стеком один и тот же вложенный {@link ItemStack} фильтра. Если менять прочность на
     * месте, {@code ItemStack.matches} решит, что слот не изменился, и пакет клиенту не
     * уйдёт — полоска и тултип замирают до переоткрытия меню. Поэтому запись всегда хранит
     * собственную копию, а изменения идут через {@link #withDamage(int)}.
     */
    public CbcGcInstalledFilter {
        filter = filter.copy();
    }

    /** Новый фильтр с изменённой прочностью — без мутации текущего стека. */
    public CbcGcInstalledFilter withDamage(int damage) {
        ItemStack updated = filter.copy();
        updated.set(DataComponents.DAMAGE, damage);
        return new CbcGcInstalledFilter(updated);
    }

    public static final Codec<CbcGcInstalledFilter> CODEC =
        ItemStack.CODEC.xmap(CbcGcInstalledFilter::new, CbcGcInstalledFilter::filter);

    public static final StreamCodec<RegistryFriendlyByteBuf, CbcGcInstalledFilter> STREAM_CODEC =
        ItemStack.STREAM_CODEC.map(CbcGcInstalledFilter::new, CbcGcInstalledFilter::filter);

    /** Сколько тиков работы осталось (в тиках, не в секундах). */
    public int remainingTicks() {
        return CbcGcFilterLifetime.remainingTicks(filter.getMaxDamage(), filter.getDamageValue());
    }

    /** Сколько секунд работы осталось — для тултипа. */
    public int remainingSeconds() {
        return CbcGcFilterLifetime.remainingSeconds(filter.getMaxDamage(), filter.getDamageValue());
    }

    /**
     * Чистая арифметика остатка вынесена в {@link CbcGcFilterLifetime}: так её можно проверить
     * JUnit-тестом без инициализации Minecraft-реестров. Методы оставлены для удобства вызова
     * из UI, но сами ничего не считают.
     */
    public static int remainingTicks(int maxDamage, int damage) {
        return CbcGcFilterLifetime.remainingTicks(maxDamage, damage);
    }

    public static int remainingSeconds(int maxDamage, int damage) {
        return CbcGcFilterLifetime.remainingSeconds(maxDamage, damage);
    }
}
