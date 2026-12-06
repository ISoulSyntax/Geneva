package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.bio.CbcGcOrganEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public abstract class OrganFoodMixin {
    @Unique private Player cbcGc$owner;
    @Inject(method="tick",at=@At("HEAD"))
    private void cbcGc$owner(Player player,CallbackInfo ci){cbcGc$owner=player;}
    @Inject(method="tick",at=@At("RETURN"))
    private void cbcGc$clearOwner(Player player,CallbackInfo ci){cbcGc$owner=null;}
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;heal(F)V"))
    private void cbcGc$naturalHeal(Player player,float amount){player.heal(CbcGcOrganEffects.regeneration(player,amount));}
    @ModifyArg(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;addExhaustion(F)V"),index=0)
    private float cbcGc$matchingCost(float cost){return cbcGc$owner==null?cost:CbcGcOrganEffects.regeneration(cbcGc$owner,cost);}
}
