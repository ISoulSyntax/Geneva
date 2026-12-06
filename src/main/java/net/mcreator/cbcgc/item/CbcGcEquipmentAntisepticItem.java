package net.mcreator.cbcgc.item;

import net.minecraft.world.item.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;

/** Treats empty equipment without exposing whether it was contaminated or any strain survived. */
public final class CbcGcEquipmentAntisepticItem extends Item {
    public CbcGcEquipmentAntisepticItem(){super(new Properties().stacksTo(16));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var held=player.getItemInHand(hand);var other=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        if(!player.isAlive() || player.isSpectator() || !net.mcreator.cbcgc.bio.CbcGcEquipmentDisinfection.eligible(player.getItemInHand(other)))return InteractionResultHolder.fail(held);
        if(!level.isClientSide) {
            net.mcreator.cbcgc.bio.CbcGcEquipmentStacks.normalizePlayer(player);
            net.mcreator.cbcgc.bio.CbcGcEquipmentDisinfection.treat(player.getItemInHand(other),System.currentTimeMillis(),player.getRandom()::nextDouble);
            held.shrink(1);
            var bottle=new ItemStack(Items.GLASS_BOTTLE);
            if(held.isEmpty())player.setItemInHand(hand,bottle);else if(!player.getInventory().add(bottle))player.drop(bottle,false);
            player.getInventory().setChanged();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> tooltip,TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.equipment_antiseptic"));
    }
}
