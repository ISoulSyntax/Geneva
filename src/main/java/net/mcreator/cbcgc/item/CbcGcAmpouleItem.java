package net.mcreator.cbcgc.item;

import java.util.List;
import net.mcreator.cbcgc.bio.CbcGcInjection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class CbcGcAmpouleItem extends Item {
    final CbcGcInjection medicine;
    public CbcGcAmpouleItem(CbcGcInjection medicine) {
        super(new Properties().stacksTo(16));
        this.medicine=medicine;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flags) {
        lines.add(Component.translatable("treatment.cbc_gc.injection."+medicine.id));
        lines.add(Component.translatable("tooltip.cbc_gc.syringe.load_medicine"));
    }
}
