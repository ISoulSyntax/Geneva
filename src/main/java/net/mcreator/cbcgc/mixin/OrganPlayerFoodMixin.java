package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.bio.CbcGcOrganEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Player.class)
public abstract class OrganPlayerFoodMixin {
    @Redirect(method="aiStep",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;heal(F)V"))
    private void cbcGc$peacefulHeal(Player player,float amount){player.heal(CbcGcOrganEffects.regeneration(player,amount));}
    @Redirect(method="eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/food/FoodProperties;)V"))
    private void cbcGc$meal(FoodData food,FoodProperties properties){CbcGcOrganEffects.eat((Player)(Object)this,food,properties);}
}
