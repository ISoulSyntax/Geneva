package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

@net.neoforged.fml.common.EventBusSubscriber
public class NitroglycerinEffectProcedure {

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        // Тик сущности, а не игрока: газы должны бить и мобов, не только владельца
        // противогаза. Клиент событие тоже получает, но урон и эффекты считает сервер.
        if (!(event.getEntity() instanceof LivingEntity)
                || event.getEntity().level().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity != null) {
            execute(
                event,
                entity.level(),
                entity.getX(),
                entity.getY(),
                entity.getZ(),
                entity
            );
        }
    }

    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        execute(null, world, x, y, z, entity);
    }

    private static void execute(
        @Nullable Event event,
        LevelAccessor world,
        double x,
        double y,
        double z,
        Entity entity
    ) {
        if (entity == null)
            return;

        if (entity instanceof LivingEntity _entity && _entity.hasEffect(CbcGcModMobEffects.NITROGLYCERIN)) {
            if (entity.isSprinting()) {
                if (Math.random() < 0.2D) {
                    if (entity instanceof LivingEntity _livEnt0) {
                        _livEnt0.removeEffect(CbcGcModMobEffects.NITROGLYCERIN);
                    }
                    if (world instanceof Level _level) {
                        if (!_level.isClientSide()) {
                            // Та же сила, что и у любого другого промокшего: бег тут лишь
                            // повод, а вещество на человеке одно. См. CbcGcConfig.
                            _level.explode(null, x, y, z, CbcGcConfig.nitroglycerinSoakedPower(),
                                Level.ExplosionInteraction.BLOCK);
                        }
                    }
                }
            }
            if (Math.random() < 0.02D) {
                if (entity instanceof LivingEntity _livEnt0) {
                    if (!_livEnt0.level().isClientSide()) {
                        if (!_livEnt0.hasEffect(MobEffects.DARKNESS)) {
                            _livEnt0.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
                        }
                    }
                }
            }
        }
    }
}