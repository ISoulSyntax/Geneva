package net.mcreator.cbcgc.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Not a drink, injection or sterile preparation. */
public final class CbcGcFiltrationBaseItem extends Item {
    public CbcGcFiltrationBaseItem(Properties properties) { super(properties); }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        super.appendHoverText(stack,context,lines,flag);
        lines.add(Component.translatable("tooltip.cbc_gc.filtration_base"));
    }
}
