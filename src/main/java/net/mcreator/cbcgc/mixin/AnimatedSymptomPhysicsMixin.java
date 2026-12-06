package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.bio.CbcGcAnimatedSymptoms;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Suppress voluntary movement only; vanilla still owns gravity, fall damage and drowning. */
@Mixin(LivingEntity.class)
public abstract class AnimatedSymptomPhysicsMixin {
    @Inject(method="isImmobile",at=@At("HEAD"),cancellable=true)
    private void cbcGc$noVoluntaryAi(CallbackInfoReturnable<Boolean> ci) {
        var entity=(LivingEntity)(Object)this;
        boolean locked=entity.level().isClientSide
                ?net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient.attack(entity,"unconsciousness")!=null
                    || net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient.attack(entity,"vomiting")!=null
                :CbcGcAnimatedSymptoms.locked(entity);
        if(locked) ci.setReturnValue(true);
    }
    @ModifyVariable(method="travel",at=@At("HEAD"),argsOnly=true)
    private Vec3 cbcGc$travel(Vec3 input) {
        var entity=(LivingEntity)(Object)this;
        boolean locked=entity.level().isClientSide
                ?net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient.attack(entity,"unconsciousness")!=null
                    || net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient.attack(entity,"vomiting")!=null
                :CbcGcAnimatedSymptoms.locked(entity);
        return locked?Vec3.ZERO:input;
    }
    @Inject(method="onClimbable",at=@At("HEAD"),cancellable=true)
    private void cbcGc$fallFromLadder(CallbackInfoReturnable<Boolean> ci) {
        var entity=(LivingEntity)(Object)this;
        boolean unconscious=entity.level().isClientSide
                ?net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient.attack(entity,"unconsciousness")!=null
                :CbcGcAnimatedSymptoms.active(entity,"unconsciousness");
        if(unconscious) ci.setReturnValue(false);
    }
    @Inject(method="jumpFromGround",at=@At("HEAD"),cancellable=true)
    private void cbcGc$jump(CallbackInfo ci) {
        var entity=(LivingEntity)(Object)this;
        if(!entity.level().isClientSide && CbcGcAnimatedSymptoms.locked(entity)) ci.cancel();
    }
}
