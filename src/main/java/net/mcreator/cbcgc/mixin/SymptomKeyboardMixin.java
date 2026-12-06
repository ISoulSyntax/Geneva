package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcSymptomClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevent queued hotbar/drop/perspective/inventory key presses before Minecraft consumes them. */
@Mixin(KeyboardHandler.class)
public abstract class SymptomKeyboardMixin {
    @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
    private void cbcGc$paralysis(long window,int key,int scanCode,int action,int modifiers,CallbackInfo ci) {
        var mc=Minecraft.getInstance();
        boolean chat=!CbcGcSymptomClient.paralyzed() && (mc.options.keyChat.matches(key,scanCode)
                || mc.options.keyCommand.matches(key,scanCode));
        if(action!=GLFW.GLFW_RELEASE && key!=GLFW.GLFW_KEY_ESCAPE && mc.screen==null
                && CbcGcSymptomClient.actionsBlocked() && !chat) ci.cancel();
    }
}
