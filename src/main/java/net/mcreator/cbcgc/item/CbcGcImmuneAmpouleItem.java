package net.mcreator.cbcgc.item;

import java.util.List;
import net.mcreator.cbcgc.bio.CbcGcImmuneDose;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

public final class CbcGcImmuneAmpouleItem extends Item {
    public CbcGcImmuneAmpouleItem(){super(new Properties().stacksTo(1));}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flags) {
        var dose=CbcGcImmuneDose.get(stack);
        if(dose!=null)lines.add(dose.label());
        lines.add(Component.translatable(dose==null?"lab.cbc_gc.blank":"tooltip.cbc_gc.syringe.load_medicine"));
    }
}
