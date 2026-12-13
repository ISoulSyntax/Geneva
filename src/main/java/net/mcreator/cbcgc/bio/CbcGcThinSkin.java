package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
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
    private static final String SHORTENED="cbc_gc_thin_skin_shortened";
    private static final double[] HEARTS={0,.25,.25,.5,.5,.75};
    private static final int[] SECONDS={0,4,4,5,5,6};

    @SubscribeEvent
    public static void onActualDamage(LivingDamageEvent.Post event) {
        if(event.getSource().is(CbcGcDamageTypes.BLEEDING)) return;
        var source=event.getSource();
        boolean trauma=source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
        processAppliedDamage(event.getEntity(),event.getNewDamage(),
                event.getReduction(DamageContainer.Reduction.ABSORPTION),event.getEntity().getRandom().nextDouble(),trauma);
    }

    /** Rolls only after applied health/absorption damage; the explicit roll makes the event seam testable. */
    public static void processAppliedDamage(LivingEntity entity,float healthDamage,float absorbedDamage,double roll) {
        processAppliedDamage(entity,healthDamage,absorbedDamage,roll,false);
    }
    public static void processAppliedDamage(LivingEntity entity,float healthDamage,float absorbedDamage,double roll,boolean trauma) {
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
                return;
            }
        }
        // A single wound per hit. Absorption, starvation and disease pulses cannot start a liver bleed.
        int liver=CbcGcOrganEffects.tier(entity,CbcGcOrganRules.System.LIVER);
        if(trauma && healthDamage>=2 && roll<CbcGcOrganEffectRules.traumaBleedChance(liver))
            start(entity,liver,gameTime);
    }

    private static void start(LivingEntity entity,int level,long now) {
        var data=entity.getPersistentData();
        data.remove(SHORTENED);
        data.putInt(LEVEL,level);
        int duration=(SECONDS[level]+CbcGcOrganEffectRules.bleedExtraSeconds(
                CbcGcOrganEffects.tier(entity,CbcGcOrganRules.System.LIVER)))*20;
        if(CbcGcTreatment.active(entity,CbcGcTreatment.Aid.ASPIRIN))duration+=40;
        if(CbcGcTreatment.active(entity,CbcGcTreatment.Aid.TRANEXAMIC))duration/=2;
        data.putLong(UNTIL,now+duration);
        data.putLong(NEXT_HIT,now+10);
        data.putLong(COOLDOWN,now+duration+600);
    }

    /** Injection only: shorten the current episode once, without shielding the next. */
    public static void shorten(LivingEntity entity) {
        var data=entity.getPersistentData();
        long now=entity.level().getGameTime(),left=data.getLong(UNTIL)-now;
        if(left<=0 || data.getBoolean(SHORTENED))return;
        long end=now+left/2;
        data.putBoolean(SHORTENED,true);
        data.putLong(UNTIL,end);
        data.putLong(COOLDOWN,end+600);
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
        data.remove(UNTIL); data.remove(NEXT_HIT); data.remove(LEVEL); data.remove(SHORTENED);
    }

    private CbcGcThinSkin() { }
}
