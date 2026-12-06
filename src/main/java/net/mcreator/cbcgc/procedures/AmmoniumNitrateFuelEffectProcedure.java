package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

@net.neoforged.fml.common.EventBusSubscriber
public class AmmoniumNitrateFuelEffectProcedure {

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
            execute(event, entity.level(), entity.getX(), entity.getY(), entity.getZ(), entity);
        }
    }

    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        execute(null, world, x, y, z, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity == null)
            return;

        if (entity instanceof LivingEntity _entity && _entity.hasEffect(CbcGcModMobEffects.AMMONIUM_NITRATE_FUEL)) {
            if (_entity.isOnFire()) {
                if (world instanceof Level _level) {
                    if (!_level.isClientSide()) {
                        _level.explode(null, x, y, z, 4.0F, Level.ExplosionInteraction.TNT);
                    }
                }
                if (Math.random() < 0.25D) {
                    if (entity instanceof LivingEntity _livEnt0) {
                        _livEnt0.removeEffect(CbcGcModMobEffects.AMMONIUM_NITRATE_FUEL);
                    }
                }
            }
        }
    }
}