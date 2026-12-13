package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** An upward light transition only; never participates in periodic symptom rolls. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcPhotophobia {
    private record Sample(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,long darkAt,boolean armed) { }
    private static final java.util.Map<LivingEntity,Sample> SAMPLES=new java.util.WeakHashMap<>();
    public static boolean transition(int light,long tick,long darkAt,boolean armed) {
        return armed && light>=14 && tick>=darkAt && tick-darkAt<=20;
    }
    public static void sample(LivingEntity entity,int light,long tick,int level) {
        sample(entity,light,tick,level,1);
    }
    public static void sample(LivingEntity entity,int light,long tick,int level,double chance) {
        var old=SAMPLES.get(entity);
        boolean same=old!=null && old.dimension().equals(entity.level().dimension());
        boolean armed=same && old.armed();
        long darkAt=same?old.darkAt():Long.MIN_VALUE;
        if(light<=6) { darkAt=tick; armed=true; }
        else if(transition(light,tick,darkAt,armed)) {
            if(chance>=1 || entity.getRandom().nextDouble()<chance)apply(entity,level);
            armed=false; // staying bright cannot retrigger; a fresh dark-to-bright crossing is required
        } else if(armed && (tick<darkAt || tick-darkAt>20)) armed=false;
        SAMPLES.put(entity,new Sample(entity.level().dimension(),darkAt,armed));
    }
    public static void apply(LivingEntity entity,int level) {
        if(level<1 || level>5 || entity.level().isClientSide || !entity.isAlive()) return;
        CbcGcSimpleSymptoms.addEffect(entity,MobEffects.DARKNESS,(level+1)*20,0);
        CbcGcSimpleSymptoms.addEffect(entity,MobEffects.MOVEMENT_SLOWDOWN,(level+1)*20,0);
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide) return;
        int level=0;double chance=0;long now=System.currentTimeMillis();
        for(var infection:CbcGcInfections.list(entity,now)) {
            if(CbcGcImmuneData.symptomsSuppressed(entity,infection.strainId()))continue;
            double protection=CbcGcImmuneData.protection(entity,infection.strainId());
            int candidate=infection.symptomLevel("photophobia",protection);
            double frequency=infection.symptomFrequency("photophobia",protection);
            if(candidate>level){level=candidate;chance=frequency;}
            else if(candidate==level)chance=Math.max(chance,frequency);
        }
        if(level==0 || !entity.isAlive()) { SAMPLES.remove(entity); return; }
        sample(entity,entity.level().getMaxLocalRawBrightness(entity.blockPosition()),entity.level().getGameTime(),level,chance);
    }
    private CbcGcPhotophobia() { }
}
