package net.mcreator.cbcgc.gasmask;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Подсказки к маске и уборка накопителя прочности.
 *
 * <p>Маска — чужой предмет, поэтому её тултип дописывается событием, а не переопределением
 * метода. Показывается либо установленный фильтр с остатком, либо прямое предупреждение, что
 * без фильтра маска от наших веществ не спасает.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID)
public final class CbcGcGasMaskEvents {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(CbcGcGasMaskFilters.GAS_MASKS)) {
            return;
        }

        CbcGcInstalledFilter installed = stack.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        if (installed == null || installed.filter().isEmpty()) {
            event.getToolTip().add(Component.translatable("tooltip.cbc_gc.mask.no_filter")
                .withStyle(ChatFormatting.RED));
            return;
        }

        event.getToolTip().add(Component.translatable("tooltip.cbc_gc.mask.filter",
                installed.filter().getHoverName(), installed.remainingSeconds())
            .withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        CbcGcGasMaskFilters.passiveTick(player);
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        CbcGcGasMaskFilters.forget(event.getEntity().getUUID());
    }

    private CbcGcGasMaskEvents() {
    }
}
