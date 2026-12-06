package net.mcreator.cbcgc.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Deliberately not a tube, fluid, blood sample, culture or biological trace. */
public final class CbcGcSafeReferenceItem extends Item {
    public CbcGcSafeReferenceItem(){super(new Properties().stacksTo(1));}
    @Override public Component getName(ItemStack stack) {
        return net.mcreator.cbcgc.diagnostic.CbcGcSafeReferences.token(stack).isEmpty()
                ?Component.translatable("reference.cbc_gc.unprepared"):super.getName(stack);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        if(net.mcreator.cbcgc.diagnostic.CbcGcSafeReferences.token(stack).isEmpty())
            lines.add(Component.translatable("reference.cbc_gc.unprepared_hint"));
        lines.add(Component.translatable("reference.cbc_gc.inert"));
        lines.add(Component.translatable("reference.cbc_gc.calibrate"));
    }
}
