package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.create.CbcGcFilterCartridge;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Cartridge resource is also visible in inventory and JEI. */
public final class CbcGcLaboratoryFilterItem extends Item {
    public CbcGcLaboratoryFilterItem() { super(new Properties()); }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> lines,TooltipFlag flag) {
        super.appendHoverText(stack,context,lines,flag);
        lines.add(Component.translatable("goggles.cbc_gc.filter_basin.uses",
                CbcGcFilterCartridge.remaining(stack),CbcGcFilterCartridge.USES));
        lines.add(Component.translatable("tooltip.cbc_gc.filter_spent_after_three"));
    }
}
