package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Event-driven thin-skin attacks; an active bleed never recursively starts another bleed. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcThinSkin {
    public static final String UNTIL="cbc_gc_thin_skin_until";
    public static final String NEXT_HIT="cbc_gc_thin_skin_next_hit";
    public static final String LEVEL="cbc_gc_thin_skin_level";
    public static final String COOLDOWN="cbc_gc_thin_skin_cooldown";
    private static final double[] HEARTS={0,.25,.25,.5,.5,.75};
    private static final int[] SECONDS={0,4,4,5,5,6};

    @SubscribeEvent
    public static void onActualDamage(LivingDamageEvent.Post event) {
        if(event.getSource().is(CbcGcDamageTypes.BLEEDING)) return;
        processAppliedDamage(event.getEntity(),event.getNewDamage(),
                event.getReduction(DamageContainer.Reduction.ABSORPTION),event.getEntity().getRandom().nextDouble());
    }

    /** Rolls only after applied health/absorption damage; the explicit roll makes the event seam testable. */
    public static void processAppliedDamage(LivingEntity entity,float healthDamage,float absorbedDamage,double roll) {
        if(entity.level().isClientSide || (healthDamage<=0 && absorbedDamage<=0)) return;
        long gameTime=entity.level().getGameTime();
        if(entity.getPersistentData().getLong(UNTIL)>gameTime || entity.getPersistentData().getLong(COOLDOWN)>gameTime) return;
        long now=System.currentTimeMillis();
        for(var infection:CbcGcInfections.list(entity,now)) {
            int level=infection.symptomLevel("bleeding",CbcGcImmuneData.protection(entity,infection.strainId()));
            if(level<1 || CbcGcSymptomDebug.status("bleeding",level)!=CbcGcSymptomDebug.Support.FULL) continue;
            var check=new CbcGcSymptomCheckEvent(entity,infection,infection.snapshot(now));
            if(check.effectiveChance("bleeding")>roll) {
                start(entity,level,gameTime);
                break;
            }
        }
    }

    private static void start(LivingEntity entity,int level,long now) {
        var data=entity.getPersistentData();
        data.putInt(LEVEL,level);
        data.putLong(UNTIL,now+SECONDS[level]*20L);
        data.putLong(NEXT_HIT,now+10);
        data.putLong(COOLDOWN,now+SECONDS[level]*20L+600); // thirty seconds between the end and next attack
    }

    public static boolean debugStart(LivingEntity entity,int level) {
        long now=entity.level().getGameTime();
        if(level<1 || level>5 || !entity.isAlive() || entity.level().isClientSide
                || entity.getPersistentData().getLong(COOLDOWN)>now) return false;
        start(entity,level,now);
        return true;
    }

    @SubscribeEvent public static void entityTick(EntityTickEvent.Post event) {
        if(event.getEntity() instanceof LivingEntity living && !living.level().isClientSide
                && living.getPersistentData().contains(UNTIL))
            tick(living,living.level().getGameTime());
    }

    public static void tick(LivingEntity entity,long gameTime) {
        var data=entity.getPersistentData();
        if(!data.contains(UNTIL)) return;
        long until=data.getLong(UNTIL);
        if(gameTime>until || !entity.isAlive()) { clear(entity); return; }
        if(gameTime<data.getLong(NEXT_HIT)) return;
        int level=data.getInt(LEVEL);
        if(level<1 || level>5) { clear(entity); return; }
        data.putLong(NEXT_HIT,gameTime+10);
        entity.hurt(CbcGcDamageTypes.bleeding(entity.level()),(float)(HEARTS[level]*2));
        bloodMark(entity);
    }

    private static void bloodMark(LivingEntity entity) {
        var from=entity.position().add(0,.25,0);
        var hit=entity.level().clip(new net.minecraft.world.level.ClipContext(from,from.add(0,-3,0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,entity));
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK || hit.getDirection()!=net.minecraft.core.Direction.UP) return;
        var point=hit.getLocation();
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,
                new net.mcreator.cbcgc.network.CbcGcBloodMarkPayload(point.x,point.y+.003,point.z,entity.getRandom().nextInt()));
    }

    @SubscribeEvent public static void dimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) { reset(e.getEntity()); }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { reset(e.getEntity()); }
    private static void reset(LivingEntity entity) { clear(entity); entity.getPersistentData().remove(COOLDOWN); }

    public static void clear(LivingEntity entity) {
        var data=entity.getPersistentData();
        data.remove(UNTIL); data.remove(NEXT_HIT); data.remove(LEVEL);
    }

    private CbcGcThinSkin() { }
}
