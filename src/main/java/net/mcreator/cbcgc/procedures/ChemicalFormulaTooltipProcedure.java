package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.init.CbcGcChemicalFormulas;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Дописывает к тултипу каждого известного вещества строку с его химической формулой.
 *
 * <p>Само вещество при этом никак не меняется: строка только добавляется к списку подсказок при
 * наведении на предмет, и то лишь на клиенте (событие {@link ItemTooltipEvent} физически
 * вызывается только при рендере тултипа).
 */
@net.neoforged.fml.common.EventBusSubscriber
public class ChemicalFormulaTooltipProcedure {

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        String formula = CbcGcChemicalFormulas.resolve(event.getItemStack());
        if (formula == null) {
            return;
        }

        event.getToolTip()
            .add(Component.translatable("tooltip.cbc_gc.formula", formula).withStyle(ChatFormatting.GRAY));
    }
}
