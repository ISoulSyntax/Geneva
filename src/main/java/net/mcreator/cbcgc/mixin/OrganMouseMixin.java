package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcOrganClient;
import net.minecraft.client.MouseHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** All GUI hit-testing, dragging, scrolling, rendering and tooltips share the same virtual coordinates. */
@Mixin(MouseHandler.class)
public abstract class OrganMouseMixin {
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;
    @Inject(method="onMove",at=@At("HEAD"),cancellable=true)
    private void cbcGc$nativeMove(long window,double x,double y,CallbackInfo ci) {
        if(CbcGcOrganClient.nativeMove(x,y)){xpos=x;ypos=y;ci.cancel();}
    }
    @Inject(method="handleAccumulatedMovement",at=@At("HEAD"))
    private void cbcGc$frame(CallbackInfo ci) {
        var delta=CbcGcOrganClient.mouseFrame(xpos,ypos);
        if(delta!=null){accumulatedDX=delta[0];accumulatedDY=delta[1];}
    }
    @Redirect(method={"onPress","onScroll","handleAccumulatedMovement"},
            at=@At(value="FIELD",target="Lnet/minecraft/client/MouseHandler;xpos:D",opcode=Opcodes.GETFIELD))
    private double cbcGc$x(MouseHandler handler){return CbcGcOrganClient.mouseX(xpos);}
    @Redirect(method={"onPress","onScroll","handleAccumulatedMovement"},
            at=@At(value="FIELD",target="Lnet/minecraft/client/MouseHandler;ypos:D",opcode=Opcodes.GETFIELD))
    private double cbcGc$y(MouseHandler handler){return CbcGcOrganClient.mouseY(ypos);}
    @Inject(method="xpos",at=@At("HEAD"),cancellable=true)
    private void cbcGc$renderX(CallbackInfoReturnable<Double> ci){if(CbcGcOrganClient.virtual())ci.setReturnValue(CbcGcOrganClient.mouseX(xpos));}
    @Inject(method="ypos",at=@At("HEAD"),cancellable=true)
    private void cbcGc$renderY(CallbackInfoReturnable<Double> ci){if(CbcGcOrganClient.virtual())ci.setReturnValue(CbcGcOrganClient.mouseY(ypos));}
}
