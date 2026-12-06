package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.network.CbcGcSymptomDebugPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** Non-craftable developer tool; opening and all symptom activations are server validated. */
public final class CbcGcSymptomDebugItem extends Item {
    public CbcGcSymptomDebugItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(level.isClientSide) PacketDistributor.sendToServer(new CbcGcSymptomDebugPayload(true,"",0));
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
