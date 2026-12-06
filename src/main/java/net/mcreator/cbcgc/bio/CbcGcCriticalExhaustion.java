package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcCriticalExhaustion {
    private static final class Attack { final int level; int elapsed; Attack(int level){this.level=level;} }
    private static final java.util.Map<LivingEntity,Attack> ACTIVE=new java.util.WeakHashMap<>();
    public static float damage(int level) { return switch(level){case 1 -> .5F; case 2,3 -> 1F; case 4 -> 1.5F; case 5 -> 2F; default -> 0;}; }
    public static boolean active(LivingEntity entity){return ACTIVE.containsKey(entity);}
    public static boolean start(LivingEntity entity,int level) {
        if(level<1 || level>5 || !entity.isAlive() || entity.level().isClientSide || active(entity)) return false;
        ACTIVE.put(entity,new Attack(level));
        CbcGcSimpleSymptoms.addEffect(entity,MobEffects.HUNGER,100,1);
        return true;
    }
    public static void tick(LivingEntity entity) {
        var attack=ACTIVE.get(entity); if(attack==null) return;
        if(!entity.isAlive()) { ACTIVE.remove(entity); return; }
        if(++attack.elapsed%10==0)
            entity.hurt(CbcGcDamageTypes.symptom(entity.level(),CbcGcDamageTypes.CRITICAL_EXHAUSTION),damage(attack.level));
        if(attack.elapsed>=100) ACTIVE.remove(entity);
    }
    @SubscribeEvent public static void tickEvent(EntityTickEvent.Post event) {
        if(event.getEntity() instanceof LivingEntity entity && !entity.level().isClientSide) tick(entity);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){ACTIVE.remove(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){ACTIVE.remove(e.getEntity());}
    private CbcGcCriticalExhaustion() { }
}
