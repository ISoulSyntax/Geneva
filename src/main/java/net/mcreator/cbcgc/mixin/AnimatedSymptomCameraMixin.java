package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class AnimatedSymptomCameraMixin {
    @Shadow protected abstract void setPosition(double x,double y,double z);
    @Inject(method="setup",at=@At("TAIL"))
    private void cbcGc$floorCamera(BlockGetter world,Entity entity,boolean detached,boolean reversed,float partial,CallbackInfo ci) {
        if(!detached && entity instanceof LivingEntity living && CbcGcAnimatedSymptomClient.attack(living,"unconsciousness")!=null) {
            var a=CbcGcAnimatedSymptomClient.attack(living,"unconsciousness");
            var p=((Camera)(Object)this).getPosition();
            double floor=net.minecraft.util.Mth.lerp(partial,entity.yo,entity.getY())+.25*living.getScale();
            setPosition(p.x,net.minecraft.util.Mth.lerp(a.intro(partial),p.y,floor),p.z);
        }
    }
}
