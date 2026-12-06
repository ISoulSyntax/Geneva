package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcUvSurfaceLight;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Immediately discard affected light meshes when a door/wall changes. Rebuild is tick-budgeted. */
@Mixin(LevelRenderer.class)
public abstract class UvSurfaceLightUpdatesMixin {
    @Inject(method="setBlockDirty(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V",at=@At("HEAD"))
    private void cbcGc$uvBlockChanged(BlockPos pos,BlockState before,BlockState after,CallbackInfo ci) {
        if(before!=after)CbcGcUvSurfaceLight.invalidate(pos);
    }
    @Inject(method="allChanged",at=@At("HEAD"))
    private void cbcGc$uvResourcesChanged(CallbackInfo ci) { CbcGcUvSurfaceLight.clear(); }
}
