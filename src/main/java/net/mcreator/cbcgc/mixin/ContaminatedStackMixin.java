package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.bio.CbcGcItemContamination;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.SlotAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep earliest expiry on explicit clicks; vanilla automation stays conservative when component values differ. */
@Mixin(ItemStack.class)
public abstract class ContaminatedStackMixin {
    @Inject(method="overrideOtherStackedOnMe",at=@At("HEAD"),cancellable=true)
    private void cbcGc$merge(ItemStack cursor,Slot slot,ClickAction action,Player player,SlotAccess carried,CallbackInfoReturnable<Boolean> ci) {
        var destination=(ItemStack)(Object)this;
        if(slot.mayPickup(player) && slot.mayPlace(cursor) && CbcGcItemContamination.mergeStacks(destination,cursor,
                action==ClickAction.SECONDARY?Math.min(destination.getCount()+1,slot.getMaxStackSize(destination)):slot.getMaxStackSize(destination),System.currentTimeMillis())) {
            carried.set(cursor.isEmpty()?ItemStack.EMPTY:cursor);slot.setChanged();ci.setReturnValue(true);
        }
    }
}
