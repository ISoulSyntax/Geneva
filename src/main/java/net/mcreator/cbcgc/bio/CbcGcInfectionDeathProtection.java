package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Grace prevents only disease/symptom lethality, not external damage and not disease progression. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcInfectionDeathProtection {
    public static boolean disease(DamageSource source) {
        return source.is(CbcGcDamageTypes.BLEEDING) || source.is(CbcGcDamageTypes.CRITICAL_EXHAUSTION)
                || source.is(CbcGcDamageTypes.RESPIRATORY_DISTRESS) || source.is(CbcGcDamageTypes.ORGAN_CRISIS);
    }
    public static boolean protectedFrom(LivingEntity entity,DamageSource source) {
        return !entity.level().isClientSide && entity.getPersistentData().getInt(CbcGcInfections.DEATH_GRACE)>0 && disease(source);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Pre event) {
        if(protectedFrom(event.getEntity(),event.getSource()))
            event.setNewDamage(Math.max(0,Math.min(event.getNewDamage(),event.getEntity().getHealth()-1)));
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if(protectedFrom(event.getEntity(),event.getSource())) {
            event.setCanceled(true);event.getEntity().setHealth(Math.max(1,event.getEntity().getHealth()));
        }
    }
    private CbcGcInfectionDeathProtection() {}
}
