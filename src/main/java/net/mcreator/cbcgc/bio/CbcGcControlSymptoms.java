package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcSymptomActivePayload;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcControlSymptoms {
    private record Lock(int ticks,double x,double y,double z,float yaw,float pitch) {
        Lock next(){return new Lock(ticks-1,x,y,z,yaw,pitch);}
    }
    private static final java.util.Map<LivingEntity,Lock> PARALYSIS=new java.util.WeakHashMap<>();
    private static final java.util.Map<LivingEntity,Integer> CONFUSION=new java.util.WeakHashMap<>();
    public static boolean paralyzed(LivingEntity entity){return entity.isAlive() && PARALYSIS.containsKey(entity);}
    public static boolean actionsBlocked(LivingEntity entity){return paralyzed(entity) || CbcGcAnimatedSymptoms.locked(entity);}
    public static boolean leftBlocked(LivingEntity entity){return actionsBlocked(entity) || entity.isAlive() && CONFUSION.containsKey(entity);}
    public static void start(LivingEntity entity,String id,int level) {
        int ticks=CbcGcSensorySymptoms.durationTicks(id,level);
        if(ticks==0 || entity.level().isClientSide || !entity.isAlive()) return;
        if(id.equals("paralysis")) {
            entity.stopUsingItem(); entity.stopRiding(); entity.setSprinting(false);
            PARALYSIS.put(entity,new Lock(ticks,entity.getX(),entity.getY(),entity.getZ(),entity.getYRot(),entity.getXRot()));
            CbcGcSimpleSymptoms.addEffect(entity,net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,ticks,4);
            if(entity instanceof ServerPlayer player) player.closeContainer();
        } else CONFUSION.put(entity,ticks);
        if(entity instanceof ServerPlayer player)
            PacketDistributor.sendToPlayer(player,new CbcGcSymptomActivePayload(id,level,ticks,entity.getYRot(),entity.getXRot()));
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if(leftBlocked(event.getEntity())) event.setCanceled(true);
    }
    public static void interact(PlayerInteractEvent event) {
        if((actionsBlocked(event.getEntity()) || event instanceof PlayerInteractEvent.LeftClickBlock && leftBlocked(event.getEntity()))
                && event instanceof net.neoforged.bus.api.ICancellableEvent cancellable)
            cancellable.setCanceled(true);
    }
    @SubscribeEvent public static void left(PlayerInteractEvent.LeftClickBlock e){interact(e);}
    @SubscribeEvent public static void rightBlock(PlayerInteractEvent.RightClickBlock e){interact(e);}
    @SubscribeEvent public static void rightItem(PlayerInteractEvent.RightClickItem e){interact(e);}
    @SubscribeEvent public static void rightEntity(PlayerInteractEvent.EntityInteract e){interact(e);}
    @SubscribeEvent public static void rightSpecific(PlayerInteractEvent.EntityInteractSpecific e){interact(e);}
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide) return;
        if(!entity.isAlive()) { clear(entity); return; }
        var lock=PARALYSIS.get(entity);
        if(lock!=null) {
            entity.setSprinting(false); entity.setDeltaMovement(0,0,0); entity.fallDistance=0;
            if(entity instanceof ServerPlayer player) {
                if(player.containerMenu!=player.inventoryMenu) player.closeContainer();
                if(player.distanceToSqr(lock.x,lock.y,lock.z)>.000001 || player.getYRot()!=lock.yaw || player.getXRot()!=lock.pitch)
                    player.connection.teleport(lock.x,lock.y,lock.z,lock.yaw,lock.pitch);
            } else { entity.setPos(lock.x,lock.y,lock.z); entity.setYRot(lock.yaw); entity.setXRot(lock.pitch); }
            if(lock.ticks<=1) PARALYSIS.remove(entity); else PARALYSIS.put(entity,lock.next());
        }
        var remaining=CONFUSION.get(entity);
        if(remaining!=null) { if(remaining<=1) CONFUSION.remove(entity); else CONFUSION.put(entity,remaining-1); }
    }
    public static void clear(LivingEntity entity) { PARALYSIS.remove(entity); CONFUSION.remove(entity); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){clear(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){clear(e.getEntity());}
    private CbcGcControlSymptoms() { }
}
