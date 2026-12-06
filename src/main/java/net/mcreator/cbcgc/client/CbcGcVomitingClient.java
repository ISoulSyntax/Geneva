package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcVomitingLockPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/** Locks gameplay input during vomiting while deliberately preserving chat and Escape/pause. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcVomitingClient {
    private static int remainingTicks;

    public static void accept(CbcGcVomitingLockPayload payload) { remainingTicks=payload.ticks(); }
    public static boolean locked() { return remainingTicks>0; }

    @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        if(locked()) { event.setSwingHand(false); event.setCanceled(true); }
    }
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre event) {
        if(locked() && !(Minecraft.getInstance().screen instanceof ChatScreen)) event.setCanceled(true);
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event) {
        if(locked() && !(Minecraft.getInstance().screen instanceof ChatScreen)) event.setCanceled(true);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(remainingTicks<=0) return;
        if(mc.player==null || mc.level==null) { remainingTicks=0; return; }
        remainingTicks--;
        if(mc.screen!=null && !(mc.screen instanceof ChatScreen) && !(mc.screen instanceof PauseScreen))
            mc.setScreen(null);
        var options=mc.options;
        options.keyUp.setDown(false); options.keyDown.setDown(false);
        options.keyLeft.setDown(false); options.keyRight.setDown(false);
        options.keyJump.setDown(false); options.keyShift.setDown(false); options.keySprint.setDown(false);
        options.keyAttack.setDown(false); options.keyUse.setDown(false); options.keyPickItem.setDown(false);
        options.keyDrop.setDown(false); options.keySwapOffhand.setDown(false); options.keyInventory.setDown(false);
        for(var key:options.keyHotbarSlots) key.setDown(false);
        mc.player.setSprinting(false);
    }

    private CbcGcVomitingClient() { }
}
