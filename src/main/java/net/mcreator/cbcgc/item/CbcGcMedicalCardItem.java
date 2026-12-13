package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcImmuneCodes;
import net.mcreator.cbcgc.bio.CbcGcImmuneData;
import net.mcreator.cbcgc.bio.CbcGcTreatment;
import net.mcreator.cbcgc.network.CbcGcMedicalCardPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Reveals only the holder's own immune code, never a strain or another player. */
public final class CbcGcMedicalCardItem extends Item {
    public CbcGcMedicalCardItem() { super(new Properties().stacksTo(1)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer && !level.isClientSide) {
            var data=CbcGcImmuneData.get(serverPlayer.serverLevel());
            var code = data.displayedCode(serverPlayer.getUUID());
            var text = String.join(" ", code.stream().map(CbcGcImmuneCodes::pairName).toList());
            var timers=CbcGcTreatment.cardTimers(serverPlayer);
            data.vaccineTimers(serverPlayer.getUUID()).forEach((id,ms)->timers.putInt(CbcGcImmuneCodes.pairName(id),(int)((ms+999)/1000)));
            PacketDistributor.sendToPlayer(serverPlayer,new CbcGcMedicalCardPayload(text,timers));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
