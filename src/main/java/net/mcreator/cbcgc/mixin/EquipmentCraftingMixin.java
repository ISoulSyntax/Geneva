package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.bio.CbcGcEquipmentStacks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Vanilla moves only one non-stackable result slot, then drops its batch remainder even with inventory space. */
@Mixin(CraftingMenu.class)
public abstract class EquipmentCraftingMixin {
    @Redirect(method="quickMoveStack",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity cbcGc$keepIndividualEquipmentBatch(Player player,ItemStack remainder,boolean randomThrow) {
        if(CbcGcEquipmentStacks.equipment(remainder) && player.getInventory().add(remainder))return null;
        return player.drop(remainder,randomThrow);
    }
}
