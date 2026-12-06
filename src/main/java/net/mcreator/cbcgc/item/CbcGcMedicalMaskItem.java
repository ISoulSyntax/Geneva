package net.mcreator.cbcgc.item;

import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.*;
import net.minecraft.network.chat.Component;

/** Consumable respiratory mask, not armor and not a chemical gas mask. */
public final class CbcGcMedicalMaskItem extends Item implements Equipable {
    public CbcGcMedicalMaskItem(){super(new Properties().durability(3600));}
    @Override public EquipmentSlot getEquipmentSlot(){return EquipmentSlot.HEAD;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(!level.isClientSide) net.mcreator.cbcgc.gasmask.CbcGcGasMaskFilters.equipMask(player,player.getItemInHand(hand));
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> tooltip,TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.medical_mask"));
    }
}
