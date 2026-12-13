package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient;
import net.mcreator.cbcgc.block.CbcGcCouchBlock;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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
    @Shadow public ModelPart body;
    @Unique private boolean cbcGc$onPillow;
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("HEAD"))
    private void cbcGc$resetPillow(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo ci) {
        if(cbcGc$onPillow) {
            head.z=head.getInitialPose().z;
            cbcGc$onPillow=false;
        }
    }
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void cbcGc$limbs(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo ci) {
        if(CbcGcCouchBlock.facing(entity)!=null) {
            cbcGc$onPillow=true;
            head.z=-2;
            head.setRotation(.10F,0,0);
            hat.copyFrom(head);
            body.setRotation(0,0,0);
            // Separate the sleeve and shoulder plates from the chest front in the reclined pose.
            rightArm.z=leftArm.z=.22F;
            rightArm.setRotation(0,0,.035F);
            leftArm.setRotation(0,0,-.035F);
            rightLeg.setRotation(0,0,.012F);
            leftLeg.setRotation(0,0,-.012F);
            return;
        }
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
