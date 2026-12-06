package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcSymptomClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Invert final deltas, not vanilla's sensitivity: cinematic smoothing must never receive negative time. */
@Mixin(MouseHandler.class)
public abstract class SymptomMouseMixin {
    @ModifyArgs(method="turnPlayer",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void cbcGc$turn(Args args) {
        if(CbcGcSymptomClient.actionsBlocked()) { args.set(0,0.0); args.set(1,0.0); }
        else {
            var movement=net.mcreator.cbcgc.client.CbcGcOrganClient.turn((double)args.get(0),(double)args.get(1));
            double sign=CbcGcSymptomClient.active("coordination_loss")?-1:1;
            args.set(0,sign*movement[0]);args.set(1,sign*movement[1]);
        }
    }
}
