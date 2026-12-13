package net.mcreator.cbcgc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class ItemUseMovementMixin {
    // Skip only vanilla's item-use movement penalty and sprint checks. The actual
    // use state, sneak speed and all other movement modifiers stay in effect.
    @ModifyExpressionValue(method={"aiStep","canStartSprinting"},
            at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean cbcGc$restrictMovementWhileUsing(boolean using) {
        return using && !((LocalPlayer)(Object)this).getUseItem().is(CbcGcModItems.FLAMETHROWER);
    }
}
