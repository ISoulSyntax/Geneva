package net.mcreator.cbcgc.mixin;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.mcreator.cbcgc.bio.CbcGcBioEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional target: moving block entities already retain their item components; water needs an explicit move. */
@Pseudo
@Mixin(targets="dev.ryanhcode.sable.api.SubLevelAssemblyHelper",remap=false)
public abstract class SableBioAssemblyMixin {
    @Inject(method="moveBlocks",at=@At("RETURN"),remap=false)
    private static void cbcGc$moveWater(ServerLevel source,SubLevelAssemblyHelper.AssemblyTransform transform,Iterable<BlockPos> blocks,CallbackInfo ci) {
        CbcGcBioEnvironment.get(source).moveWater(transform.getLevel(),blocks,transform::apply,System.currentTimeMillis());
        for(var pos:blocks) {
            if(source!=transform.getLevel() || !pos.equals(transform.apply(pos)))net.mcreator.cbcgc.fluid.CbcGcGasField.unregisterSource(source,pos);
            net.mcreator.cbcgc.fluid.CbcGcGasField.registerSource(transform.getLevel(),transform.apply(pos));
        }
    }
}
