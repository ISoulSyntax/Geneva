package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Also affects armor; PlayerModel copies these poses into jacket/sleeves after super.setupAnim. */
@Mixin(HumanoidModel.class)
public abstract class AnimatedSymptomModelMixin {
    @Shadow public ModelPart head;
    @Shadow public ModelPart hat;
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart rightLeg;
    @Shadow public ModelPart leftLeg;
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void cbcGc$limbs(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo ci) {
        var a=CbcGcAnimatedSymptomClient.primary(entity); if(a==null) return;
        var pose=a.pose(age-entity.tickCount);
        if(CbcGcAnimatedSymptomClient.attack(entity,"unconsciousness")!=null) {
            float blend=a.intro(age-entity.tickCount),standing=1-blend;
            head.xRot*=standing; head.yRot*=standing;
            rightArm.xRot*=standing; leftArm.xRot*=standing;
            rightLeg.xRot*=standing; leftLeg.xRot*=standing;
            rightArm.zRot=rightArm.zRot*standing+pose.arm();
            leftArm.zRot=leftArm.zRot*standing-pose.arm();
        } else {
            head.xRot+=pose.headPitch(); rightArm.xRot+=pose.arm(); leftArm.xRot-=pose.arm();
            rightLeg.xRot+=pose.leg(); leftLeg.xRot-=pose.leg();
        }
        hat.copyFrom(head);
    }
}
