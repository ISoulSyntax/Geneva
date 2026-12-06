package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

@net.neoforged.fml.common.EventBusSubscriber
public class CrystalBlueAddictedEffectProcedure {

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

        if (entity instanceof LivingEntity _entity && _entity.hasEffect(CbcGcModMobEffects.CRYSTAL_BLUE_ADDICTION)) {
            if (!(entity instanceof LivingEntity _livEnt1 && _livEnt1.hasEffect(CbcGcModMobEffects.CRYSTAL_BLUE_HIGH))) {
                if (!_entity.level().isClientSide()) {
                    if (!_entity.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                        _entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1, false, false));
                    }
                    if (!_entity.hasEffect(MobEffects.BLINDNESS)) {
                        _entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 0, false, false));
                    }
                    if (Math.random() < 0.005D) {
                        if (!_entity.hasEffect(MobEffects.WEAKNESS)) {
                            _entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 3, false, false));
                        }
                    }
                }
            }
        }
    }
}