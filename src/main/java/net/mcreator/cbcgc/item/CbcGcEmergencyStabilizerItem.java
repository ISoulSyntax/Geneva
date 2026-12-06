package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcOrganCrises;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** Temporary fictional test medicine, intentionally without a recipe or a complete pharmacy system. */
public final class CbcGcEmergencyStabilizerItem extends Item {
    public CbcGcEmergencyStabilizerItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer server) {
            int rescued=CbcGcOrganCrises.stabilize(server);
            if(rescued==0){server.displayClientMessage(Component.translatable("debug.cbc_gc.progression.no_rescue"),true);return InteractionResultHolder.fail(stack);}
            if(!server.isCreative())stack.shrink(1);
            server.displayClientMessage(Component.translatable("debug.cbc_gc.progression.rescued"),true);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> lines,TooltipFlag flags) {
        lines.add(Component.translatable("debug.cbc_gc.progression.stabilizer_hint"));
    }
}
