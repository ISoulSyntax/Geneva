package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcAnimatedSymptomPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Complete transient attacks, independent of bed/sleep state and persistent infection clocks. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcAnimatedSymptoms {
    public static final java.util.Set<String> IDS=java.util.Set.of("vomiting","convulsions","unconsciousness");
    public static final class Attack {
        public final String id;
        public final int level,total;
        public final double x,z;
        public final float yaw,pitch;
        public int remaining;
        private Attack(LivingEntity entity,String id,int level) {
            this.id=id; this.level=level; total=duration(id,level); remaining=total;
            x=entity.getX(); z=entity.getZ(); yaw=entity.getYRot(); pitch=entity.getXRot();
        }
    }
    private static final java.util.Map<LivingEntity,java.util.Map<String,Attack>> ACTIVE=new java.util.WeakHashMap<>();
    public static int duration(String id,int level) {
        if(level<1 || level>5) return 0;
        return switch(id) {
            case "vomiting" -> (level+2)*20;
            case "convulsions" -> (level+1)*20;
            case "unconsciousness" -> level*100;
            default -> 0;
        };
    }
    public static Attack attack(LivingEntity entity,String id) {
        var states=ACTIVE.get(entity); return states==null?null:states.get(id);
    }
    public static boolean active(LivingEntity entity,String id){return entity.isAlive() && attack(entity,id)!=null;}
    public static Attack lock(LivingEntity entity) {
        if(!entity.isAlive()) return null;
        var unconscious=attack(entity,"unconsciousness");
        return unconscious!=null?unconscious:attack(entity,"vomiting");
    }
    public static boolean locked(LivingEntity entity){return lock(entity)!=null;}
    public static CbcGcAnimatedSymptomPayload state(LivingEntity entity,Attack a) {
        return new CbcGcAnimatedSymptomPayload(entity.getId(),entity.getUUID(),a.id,a.level,a.total,a.remaining,a.yaw,a.pitch);
    }
    public static boolean start(LivingEntity entity,String id,int level) {
        if(duration(id,level)==0 || entity.level().isClientSide || !entity.isAlive() || active(entity,id)) return false;
        var a=new Attack(entity,id,level);
        ACTIVE.computeIfAbsent(entity,key->new java.util.HashMap<>()).put(id,a);
        if(!id.equals("convulsions")) {
            entity.stopUsingItem(); entity.stopRiding(); entity.setSprinting(false); entity.setShiftKeyDown(false);
            entity.setJumping(false);
            if(entity instanceof ServerPlayer p) p.closeContainer();
        }
        if(id.equals("vomiting")) {
            CbcGcSimpleSymptoms.addEffect(entity,MobEffects.HUNGER,a.total,level>=4?1:0);
            if(level>=3) CbcGcSimpleSymptoms.addEffect(entity,MobEffects.WEAKNESS,a.total,0);
        } else if(id.equals("unconsciousness")) CbcGcSimpleSymptoms.addEffect(entity,MobEffects.DARKNESS,a.total,0);
        else if(entity instanceof ServerPlayer p) {
            p.closeContainer();
            CbcGcNeurologicalSymptoms.dropHotbar(p,level+1);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,state(entity,a));
        return true;
    }
    public static void tick(LivingEntity entity) {
        var states=ACTIVE.get(entity); if(states==null) return;
        if(!entity.isAlive() || entity.isRemoved()) { clear(entity); return; }
        var lock=lock(entity);
        if(lock!=null) {
            entity.stopRiding(); entity.setSprinting(false); entity.setShiftKeyDown(false); entity.setJumping(false);
            var movement=entity.getDeltaMovement(); entity.setDeltaMovement(0,movement.y,0);
            // Never pin Y, reset fallDistance, disable gravity or grant underwater breathing.
            entity.setPos(lock.x,entity.getY(),lock.z); entity.setYRot(lock.yaw); entity.setXRot(lock.pitch);
            if(entity instanceof ServerPlayer p && p.containerMenu!=p.inventoryMenu) p.closeContainer();
        }
        var iterator=states.values().iterator();
        while(iterator.hasNext()) {
            var a=iterator.next();
            // Darkness must cover the entire unconscious interval, even after external effect removal.
            if(a.id.equals("unconsciousness") && !entity.hasEffect(MobEffects.DARKNESS))
                CbcGcSimpleSymptoms.addEffect(entity,MobEffects.DARKNESS,a.remaining,0);
            if(--a.remaining<=0) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,state(entity,a)); iterator.remove();
            }
        }
        if(states.isEmpty()) ACTIVE.remove(entity);
    }
    public static void stopVomiting(LivingEntity entity) {
        var states=ACTIVE.get(entity);
        if(states==null)return;
        var attack=states.remove("vomiting");
        if(attack==null)return;
        if(states.isEmpty())ACTIVE.remove(entity);
        attack.remaining=0;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,state(entity,attack));
    }
    public static void clear(LivingEntity entity) {
        var states=ACTIVE.remove(entity); if(states==null) return;
        for(var a:states.values()) { a.remaining=0; PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,state(entity,a)); }
    }
    @SubscribeEvent public static void tickEvent(EntityTickEvent.Post e) {
        if(e.getEntity() instanceof LivingEntity entity && !entity.level().isClientSide) tick(entity);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof LivingEntity entity) {
            var states=ACTIVE.get(entity);
            if(states!=null) for(var a:states.values()) PacketDistributor.sendToPlayer(p,state(entity,a));
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){clear(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){clear(e.getEntity());}
    @SubscribeEvent public static void death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e){clear(e.getEntity());}
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){ACTIVE.clear();}
    private CbcGcAnimatedSymptoms() { }
}
