package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcControlClient {
    private static boolean allowedScreen(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof PauseScreen || screen instanceof net.minecraft.client.gui.screens.ChatScreen && !CbcGcSymptomClient.paralyzed();
    }
    @SubscribeEvent public static void move(MovementInputUpdateEvent event) {
        var input=event.getInput();
        if(CbcGcSymptomClient.actionsBlocked()) {
            input.forwardImpulse=0; input.leftImpulse=0;
            input.up=false; input.down=false; input.left=false; input.right=false;
            input.jumping=false; input.shiftKeyDown=false;
        } else if(CbcGcSymptomClient.active("coordination_loss")) {
            input.forwardImpulse=-input.forwardImpulse; input.leftImpulse=-input.leftImpulse;
            boolean up=input.up; input.up=input.down; input.down=up;
            boolean left=input.left; input.left=input.right; input.right=left;
        }
    }
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre event) {
        if(allowedScreen(Minecraft.getInstance().screen)) return; // preserve chat and disconnect/quit
        if(CbcGcSymptomClient.actionsBlocked() && Minecraft.getInstance().screen==null
                || event.getButton()==0 && CbcGcSymptomClient.leftBlocked()) event.setCanceled(true);
    }
    @SubscribeEvent public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if(event.getButton()==0 && CbcGcSymptomClient.leftBlocked()
                && !allowedScreen(event.getScreen())) event.setCanceled(true);
    }
    @SubscribeEvent public static void drag(ScreenEvent.MouseDragged.Pre event) {
        if(event.getMouseButton()==0 && CbcGcSymptomClient.leftBlocked()
                && !allowedScreen(event.getScreen())) event.setCanceled(true);
    }
    @SubscribeEvent public static void screenMouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if(event.getButton()==0 && CbcGcSymptomClient.leftBlocked()
                && !allowedScreen(event.getScreen())) event.setCanceled(true);
    }
    @SubscribeEvent public static void action(InputEvent.InteractionKeyMappingTriggered event) {
        if(CbcGcSymptomClient.actionsBlocked() || event.isAttack() && CbcGcSymptomClient.leftBlocked()) {
            event.setSwingHand(false); event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event) {
        if(CbcGcSymptomClient.actionsBlocked() && Minecraft.getInstance().screen==null) event.setCanceled(true);
    }
    @SubscribeEvent public static void open(ScreenEvent.Opening event) {
        if(CbcGcSymptomClient.actionsBlocked() && event.getNewScreen() instanceof AbstractContainerScreen<?>
                || CbcGcSymptomClient.paralyzed() && event.getNewScreen() instanceof net.minecraft.client.gui.screens.ChatScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!CbcGcSymptomClient.actionsBlocked()) return;
        var mc=Minecraft.getInstance();
        if(mc.player==null) return;
        var movement=mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(0,CbcGcSymptomClient.paralyzed()?0:movement.y,0); mc.player.setSprinting(false);
        if(mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
        var o=mc.options;
        for(var key:new net.minecraft.client.KeyMapping[]{o.keyUp,o.keyDown,o.keyLeft,o.keyRight,o.keyJump,o.keyShift,
                o.keySprint,o.keyAttack,o.keyUse,o.keyPickItem,o.keyDrop,o.keyInventory,o.keySwapOffhand}) key.setDown(false);
        for(var key:o.keyHotbarSlots) key.setDown(false);
    }
    private CbcGcControlClient() { }
}
