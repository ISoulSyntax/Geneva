package net.mcreator.cbcgc.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient;
import net.mcreator.cbcgc.client.CbcGcCouchBody;
import net.mcreator.cbcgc.block.CbcGcCouchBlock;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Transform vanilla/custom living renderers without using actual sleeping/death state. */
@Mixin(LivingEntityRenderer.class)
public abstract class AnimatedSymptomRendererMixin {
    @Inject(method="setupRotations",at=@At("HEAD"),cancellable=true)
    private void cbcGc$lieDown(LivingEntity entity,PoseStack stack,float bob,float yaw,float partial,float scale,CallbackInfo ci) {
        var facing=CbcGcCouchBlock.facing(entity);
        if(facing==null)return;
        CbcGcCouchBody.align(stack,facing);
        ci.cancel();
    }
    @Inject(method="setupRotations",at=@At("TAIL"))
    private void cbcGc$animated(LivingEntity entity,PoseStack stack,float bob,float yaw,float partial,float scale,CallbackInfo ci) {
        var a=CbcGcAnimatedSymptomClient.primary(entity); if(a==null) return;
        var pose=a.pose(partial);
        if(CbcGcAnimatedSymptomClient.attack(entity,"unconsciousness")!=null) {
            stack.translate(0,.18*a.intro(partial),0); stack.mulPose(Axis.ZP.rotationDegrees(pose.bodyRoll()));
        } else {
            stack.translate(0,entity.getBbHeight()*.5/scale,0);
            stack.mulPose(Axis.XP.rotationDegrees(pose.rendererPitch())); stack.mulPose(Axis.ZP.rotationDegrees(pose.bodyRoll()));
            stack.translate(0,-entity.getBbHeight()*.5/scale,0);
        }
    }
}
