package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.bio.CbcGcControlSymptoms;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Complements client input blocking with authoritative inventory/action packet checks. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SymptomServerInputMixin {
    @Shadow public ServerPlayer player;
    @Inject(method="handlePlayerCommand",at=@At("HEAD"),cancellable=true)
    private void cbcGc$breathingSprint(net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket packet,CallbackInfo ci) {
        if(player.server.isSameThread() && packet.getAction()==net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING
                && (net.mcreator.cbcgc.bio.CbcGcBreathing.active(player)
                    || net.mcreator.cbcgc.bio.CbcGcOrganEffects.sprintBlocked(player))) {
            player.setSprinting(false); ci.cancel();
        }
    }
    @Inject(method={"handleUseItem","handleUseItemOn","handleInteract","handlePlayerAction","handleSetCarriedItem",
            "handleSetCreativeModeSlot","handlePickItem","handleContainerButtonClick","handlePlaceRecipe","handlePlayerCommand",
            "handlePlayerInput","handlePlayerAbilities","handlePaddleBoat"},at=@At("HEAD"),cancellable=true)
    private void cbcGc$paralysis(CallbackInfo ci) {
        if(player.server.isSameThread() && CbcGcControlSymptoms.actionsBlocked(player)) ci.cancel();
    }
    @Inject(method="handleContainerClick",at=@At("HEAD"),cancellable=true)
    private void cbcGc$container(ServerboundContainerClickPacket packet,CallbackInfo ci) {
        if(!player.server.isSameThread()) return;
        if(CbcGcControlSymptoms.actionsBlocked(player) || packet.getButtonNum()==0 && CbcGcControlSymptoms.leftBlocked(player)) {
            player.containerMenu.broadcastFullState();
            ci.cancel();
        }
    }
    @ModifyVariable(method="handleMovePlayer",at=@At("HEAD"),argsOnly=true)
    private net.minecraft.network.protocol.game.ServerboundMovePlayerPacket cbcGc$lockedMovement(net.minecraft.network.protocol.game.ServerboundMovePlayerPacket packet) {
        if(!player.server.isSameThread()) return packet;
        var lock=net.mcreator.cbcgc.bio.CbcGcAnimatedSymptoms.lock(player);
        if(lock==null) return packet;
        // Keep vanilla's vertical movement validation: the attack does not suspend a falling/drowning player.
        return new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(lock.x,packet.getY(player.getY()),lock.z,
                lock.yaw,lock.pitch,packet.isOnGround());
    }
}
