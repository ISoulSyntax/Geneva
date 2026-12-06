package net.mcreator.cbcgc.gasmask;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * ПКМ по противогазу в руке.
 *
 * <p>Событие {@link PlayerInteractEvent.RightClickItem} срабатывает из
 * {@code CommonHooks.onItemRightClick} <b>до</b> {@code Item.use}, и на клиенте, и на
 * сервере. Поэтому оно перехватывает маску раньше CBC-шного {@code GasMaskItem.use},
 * который умеет только обычный слот шлема и ничего не знает про Shift.
 *
 * <ul>
 *   <li><b>Shift + ПКМ</b> — снять фильтр, сохранив его прочность.</li>
 *   <li><b>ПКМ</b> — надеть: сначала свободный curios-слот {@code head}, иначе слот шлема.</li>
 * </ul>
 *
 * <p>Событие отменяется на обеих сторонах: клиент не должен предсказывать чужой
 * {@code use}, а сервер выполняет действие и рассылает изменения инвентаря.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID)
public final class CbcGcGasMaskInteractions {

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(CbcGcGasMaskFilters.GAS_MASKS)) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (event.getLevel().isClientSide()) {
            return;
        }

        Player player = event.getEntity();
        if (player.isSecondaryUseActive()) {
            CbcGcGasMaskFilters.removeFilter(player, stack);
        } else {
            CbcGcGasMaskFilters.equipMask(player, stack);
        }
    }

    private CbcGcGasMaskInteractions() {
    }
}
