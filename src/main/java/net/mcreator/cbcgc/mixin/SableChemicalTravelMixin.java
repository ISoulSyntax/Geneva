package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.fluid.CbcGcFluidSpace;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Sable populates fluid heights/eye immersion, but vanilla travel still samples only the main world. */
@Mixin(LivingEntity.class)
public abstract class SableChemicalTravelMixin {
    @ModifyVariable(method="travel",at=@At("STORE"),ordinal=0)
    private FluidState cbcGc$physicalFluid(FluidState original) {
        return CbcGcFluidSpace.travelFluid((LivingEntity)(Object)this,original);
    }
}
