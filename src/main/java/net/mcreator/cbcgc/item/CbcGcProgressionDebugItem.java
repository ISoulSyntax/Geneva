package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcProgressionDebug;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** Read-only, non-craftable host progression inspector. Never skips incubation or changes a host. */
public final class CbcGcProgressionDebugItem extends Item {
    public CbcGcProgressionDebugItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(player instanceof ServerPlayer server)CbcGcProgressionDebug.open(server,server);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack,Player player,LivingEntity target,InteractionHand hand) {
        if(player instanceof ServerPlayer server)CbcGcProgressionDebug.open(server,target);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("debug.cbc_gc.progression.tooltip"));
    }
}
