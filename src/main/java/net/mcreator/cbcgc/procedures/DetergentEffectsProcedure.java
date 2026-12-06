package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

@net.neoforged.fml.common.EventBusSubscriber
public class DetergentEffectsProcedure {

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        // Тик сущности, а не игрока: газы должны бить и мобов, не только владельца
        // противогаза. Клиент событие тоже получает, но урон и эффекты считает сервер.
        if (!(event.getEntity() instanceof LivingEntity)
                || event.getEntity().level().isClientSide()) {
            return;
        }
        execute(event, event.getEntity());
    }

    public static void execute(Entity entity) {
        execute(null, entity);
    }

    private static void execute(@Nullable Event event, Entity entity) {
        if (entity == null)
            return;

        if (entity instanceof LivingEntity _entity && _entity.hasEffect(CbcGcModMobEffects.DETERGENT_SOAKED)) {
            if (entity instanceof LivingEntity _livEnt0) {
                _livEnt0.removeEffect(CbcGcModMobEffects.NAPALM_SOAKED);
                _livEnt0.removeEffect(CbcGcModMobEffects.NAPALM_BURNING);
                _livEnt0.removeEffect(CbcGcModMobEffects.SULFURIC_ACID_SOAKED);
                _livEnt0.removeEffect(CbcGcModMobEffects.AMMONIUM_NITRATE_FUEL);
                _livEnt0.removeEffect(CbcGcModMobEffects.NITROGLYCERIN);
            }
        }
    }
}