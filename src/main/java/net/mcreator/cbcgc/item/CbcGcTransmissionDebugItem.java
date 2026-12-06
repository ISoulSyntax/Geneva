package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcTransmissionDebug;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** Non-craftable monitor; all inspection and incubation changes are server-owned. */
public final class CbcGcTransmissionDebugItem extends Item {
    public CbcGcTransmissionDebugItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(player instanceof net.minecraft.server.level.ServerPlayer server) {
            if(player.isShiftKeyDown())server.getPersistentData().remove(CbcGcTransmissionDebug.TARGET);
            CbcGcTransmissionDebug.report(server,CbcGcTransmissionDebug.watched(server));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.cbc_gc.transmission_debug"));
    }
}
