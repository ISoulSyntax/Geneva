package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Готовая проба патогена. Публичная часть — идентификатор штамма; скрытые коды
 * (совместимость/ДНК) в предмет не кладутся, они будут жить на сервере.
 */
public class CbcGcPathogenItem extends Item {

    public CbcGcPathogenItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String strain = stack.get(CbcGcModDataComponents.STRAIN_ID.get());
        if (strain != null && !strain.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.pathogen.strain", strain)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
