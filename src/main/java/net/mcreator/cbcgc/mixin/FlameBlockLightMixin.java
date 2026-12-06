package net.mcreator.cbcgc.mixin;

import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only loaded on the client. Never changes block states or server lighting. */
@Mixin(BlockLightEngine.class)
public abstract class FlameBlockLightMixin {
    @Inject(method="getEmission",at=@At("RETURN"),cancellable=true)
    private void cbcgc$flameLight(long pos,BlockState state,CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Math.max(cir.getReturnValueI(),
                net.mcreator.cbcgc.client.CbcGcFlameLight.emission(((FlameLightEngineAccess)(Object)this).cbcgc$chunkSource().getLevel(),pos)));
    }
}
