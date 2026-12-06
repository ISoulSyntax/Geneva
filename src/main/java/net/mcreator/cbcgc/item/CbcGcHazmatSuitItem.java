package net.mcreator.cbcgc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * ОЗК — общевойсковой защитный комплект.
 *
 * <p>Защищает кожу от кислот и напалма, но только пока вещество не поднялось выше первого
 * блока ног: костюм не герметичен сверху. Дыхание он не закрывает — для этого нужен
 * противогаз с фильтром.
 */
public class CbcGcHazmatSuitItem extends ArmorItem {

    public CbcGcHazmatSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.hazmat.set")
            .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.cbc_gc.hazmat.contact")
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.hazmat.depth")
            .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.hazmat.vapor")
            .withStyle(ChatFormatting.DARK_GRAY));
    }
}
