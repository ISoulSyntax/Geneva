package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.mcreator.cbcgc.network.CbcGcBreathingStatePayload;
import net.mcreator.cbcgc.network.CbcGcBreathingInputPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Authoritative timing; clients never submit a claimed hit, damage, level or success count. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcBreathing {
    public static final int STEP_UNITS=363; // 200 units per original tick: 1.1 × 1.1 × 1.5 speed, no rounding
    private static final java.util.Map<ServerPlayer,Round> ACTIVE=new java.util.WeakHashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger NEXT=new java.util.concurrent.atomic.AtomicInteger(1);
    public static final class Round {
        public final int session,level;
        public int cycle,tick,successes,misses,elapsed;
        public boolean uiPaused,paused,resolved;
        public Round(int session,int level){this.session=session;this.level=level;}
        public boolean done(){return successes>=required(level) || misses>=12 || elapsed>=1200;}
        public boolean inZone(){return Math.abs(position(level,cycle,tick)-.5)<=zone(level)/2;}
        /** A result consumes the pass, never the runner's motion. */
        public boolean press(int expectedCycle) {
            if(paused || done() || resolved || expectedCycle!=cycle) return false;
            boolean success=inZone();
            if(success) successes++; else misses++;
            resolved=true;
            return !success;
        }
        public boolean advance() {
            if(paused || done()) return false;
            elapsed++; tick+=STEP_UNITS;
            boolean miss=!resolved && tick/(double)passUnits(level)>.5+zone(level)/2;
            if(miss) { misses++; resolved=true; }
            if(tick>=passUnits(level)) {
                tick-=passUnits(level); cycle++; resolved=false;
            }
            return miss;
        }
    }
    public static double zone(int level){return (45-5*level)/100.0*.8;}
    public static double period(int level){return passUnits(level)/(double)STEP_UNITS;}
    public static int passUnits(int level){return (66-6*level)*200;}
    /** Triangular motion supports fractional render ticks and preserves overshoot at either edge. */
    public static double position(int level,int cycle,double phase) {
        double end=passUnits(level),path=((cycle&1)*end+phase)%(2*end);
        return path<=end?path/end:2-path/end;
    }
    public static int required(int level){return 2+2*level;}
    public static float damage(int level){return level<=2?1:level<=4?2:3;}
    public static boolean active(LivingEntity entity){return ACTIVE.containsKey(entity);}
    public static Round round(ServerPlayer player){return ACTIVE.get(player);}
    public static boolean start(LivingEntity entity,int level) {
        if(!(entity instanceof ServerPlayer player) || level<1 || level>5 || !player.isAlive() || active(player)) return false;
        var round=new Round(NEXT.getAndIncrement(),level);
        round.paused=player.containerMenu!=player.inventoryMenu;
        ACTIVE.put(player,round); player.setSprinting(false); sync(player,round); return true;
    }
    private static boolean serverPaused(ServerPlayer player) {
        return CbcGcControlSymptoms.actionsBlocked(player) || CbcGcVomitingLock.active(player)
                || player.containerMenu!=player.inventoryMenu || player.isSleeping();
    }
    public static void input(ServerPlayer player,CbcGcBreathingInputPayload packet) {
        var round=ACTIVE.get(player);
        if(round==null || !player.isAlive() || packet.session()!=round.session) return;
        if(packet.action()==1 || packet.action()==2) {
            boolean ui=packet.action()==1,paused=ui || serverPaused(player);
            if(ui==round.uiPaused && paused==round.paused) return;
            round.uiPaused=ui; round.paused=paused;
            sync(player,round); return;
        }
        if(packet.action()!=0 || serverPaused(player) || round.uiPaused) return;
        if(round.press(packet.cycle())) hurt(player,round);
        if(round.done()) finish(player,round); else sync(player,round);
    }
    private static void hurt(ServerPlayer player,Round round) {
        player.hurt(CbcGcDamageTypes.symptom(player.level(),CbcGcDamageTypes.RESPIRATORY_DISTRESS),damage(round.level));
    }
    public static void tick(ServerPlayer player) {
        var round=ACTIVE.get(player); if(round==null) return;
        if(!player.isAlive()) { stop(player); return; }
        player.setSprinting(false);
        boolean oldPaused=round.paused;
        round.paused=round.uiPaused || serverPaused(player);
        int oldCycle=round.cycle;
        boolean miss=round.advance();
        if(miss) hurt(player,round);
        if(!player.isAlive()) stop(player);
        else if(round.done()) finish(player,round);
        else if(miss || oldCycle!=round.cycle || oldPaused!=round.paused || !round.paused && round.elapsed%5==0) sync(player,round);
    }
    private static void finish(ServerPlayer player,Round round) {
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(round.successes>=required(round.level)
                ?"message.cbc_gc.breathing.success":"message.cbc_gc.breathing.failed"),true);
        stop(player);
    }
    private static void sync(ServerPlayer player,Round round) {
        PacketDistributor.sendToPlayer(player,new CbcGcBreathingStatePayload(round.session,round.level,round.cycle,
                round.tick,round.successes,(round.paused?3:1)|(round.resolved?4:0)));
    }
    public static void stop(ServerPlayer player) {
        var round=ACTIVE.remove(player);
        if(round!=null) PacketDistributor.sendToPlayer(player,new CbcGcBreathingStatePayload(round.session,round.level,round.cycle,0,round.successes,0));
    }
    @SubscribeEvent public static void tickEvent(EntityTickEvent.Post e) { if(e.getEntity() instanceof ServerPlayer p) tick(p); }
    @SubscribeEvent public static void jump(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) {
        if(!e.getEntity().level().isClientSide && active(e.getEntity())) {
            var movement=e.getEntity().getDeltaMovement(); e.getEntity().setDeltaMovement(movement.x,0,movement.z);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p) stop(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p) stop(p);}
    private CbcGcBreathing() { }
}
