package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.bio.CbcGcEquipmentStacks;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** F3+H's component count must not serve as a contamination detector for otherwise identical equipment. */
@EventBusSubscriber(modid="cbc_gc",value=Dist.CLIENT)
public final class CbcGcEquipmentTooltip {
    @SubscribeEvent public static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if(CbcGcEquipmentStacks.equipment(event.getItemStack()))event.getToolTip().removeIf(line ->
                line.getContents() instanceof TranslatableContents translated && translated.getKey().equals("item.components"));
    }
    private CbcGcEquipmentTooltip() { }
}
