package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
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
public class MustardGasEffectProcedure {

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
            execute(event, entity.level(), entity);
        }
    }

    public static void execute(LevelAccessor world, Entity entity) {
        execute(null, world, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, Entity entity) {
        if (entity == null)
            return;

        if (entity instanceof LivingEntity _entity && _entity.hasEffect(CbcGcModMobEffects.MUSTARD_GAS_POISON)) {
            if (!_entity.level().isClientSide()) {
                if (!_entity.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                    _entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false));
                }
                if (!_entity.hasEffect(MobEffects.BLINDNESS)) {
                    _entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 1, false, false));
                }
                if (Math.random() < 0.01D) {
                    if (world instanceof Level _level) {
                        _entity.hurt(CbcGcDamageTypes.chemical(_level), 1.0F);
                    }
                }
            }
        }
    }
}