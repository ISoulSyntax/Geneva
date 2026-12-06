package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.CbcGcMod;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Intercept before vanilla trading/taming/riding; respect previously cancelled protection events. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcSyringeInteractions {
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if(event.getItemStack().getItem() instanceof CbcGcSyringeItem syringe) {
            event.setCancellationResult(syringe.draw(event.getEntity(),event.getTarget(),event.getHand()));
            event.setCanceled(true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if(event.getItemStack().getItem() instanceof CbcGcSyringeItem syringe) {
            event.setCancellationResult(syringe.draw(event.getEntity(),event.getTarget(),event.getHand()));
            event.setCanceled(true);
        }
    }
    private CbcGcSyringeInteractions() { }
}
