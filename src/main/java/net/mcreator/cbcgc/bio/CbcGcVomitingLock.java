package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcVomitingLockPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-authoritative gameplay-action lock for the duration of a vomiting animation. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcVomitingLock {
    public static final String UNTIL="cbc_gc_vomiting_until";

    public static void start(ServerPlayer player,int durationTicks) {
        int ticks=Math.max(1,Math.min(20*10,durationTicks));
        player.getPersistentData().putLong(UNTIL,player.level().getGameTime()+ticks);
        sync(player,ticks);
    }
    public static boolean active(net.minecraft.world.entity.player.Player player) {
        return player.getPersistentData().getLong(UNTIL)>player.level().getGameTime();
    }
    private static void sync(ServerPlayer player,int remaining) {
        PacketDistributor.sendToPlayer(player,new CbcGcVomitingLockPayload(remaining));
    }
    private static void cancel(PlayerInteractEvent event) {
        if(active(event.getEntity())) {
            ((ICancellableEvent)event).setCanceled(true);
            if(event instanceof PlayerInteractEvent.EntityInteract interact)
                interact.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            if(event instanceof PlayerInteractEvent.EntityInteractSpecific interact)
                interact.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        }
    }

    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if(active(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void blockLeft(PlayerInteractEvent.LeftClickBlock event) { cancel(event); }
    @SubscribeEvent public static void blockRight(PlayerInteractEvent.RightClickBlock event) { cancel(event); }
    @SubscribeEvent public static void itemRight(PlayerInteractEvent.RightClickItem event) { cancel(event); }
    @SubscribeEvent public static void entityRight(PlayerInteractEvent.EntityInteract event) { cancel(event); }
    @SubscribeEvent public static void entityRightSpecific(PlayerInteractEvent.EntityInteractSpecific event) { cancel(event); }
    @SubscribeEvent public static void toss(ItemTossEvent event) {
        if(active(event.getPlayer())) {
            event.getPlayer().getInventory().add(event.getEntity().getItem().copy());
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void containerOpen(PlayerContainerEvent.Open event) {
        if(active(event.getEntity())) event.getEntity().closeContainer();
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer player)) return;
        long until=player.getPersistentData().getLong(UNTIL);
        if(until<=0) return;
        long remaining=until-player.level().getGameTime();
        if(remaining<=0) {
            player.getPersistentData().remove(UNTIL);
            sync(player,0);
            return;
        }
        player.setSprinting(false);
        player.setDeltaMovement(0,0,0);
        if(player.containerMenu!=player.inventoryMenu) player.closeContainer();
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) {
            long remaining=player.getPersistentData().getLong(UNTIL)-player.level().getGameTime();
            if(remaining>0) sync(player,(int)Math.min(Integer.MAX_VALUE,remaining));
            else player.getPersistentData().remove(UNTIL);
        }
    }

    private CbcGcVomitingLock() { }
}
