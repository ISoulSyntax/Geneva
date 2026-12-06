package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

/**
 * Холодный напалм не делает ничего.
 *
 * <p>Процедура осталась пустой не по недосмотру, а потому что раньше в ней жила вся механика
 * горения: {@code entity.igniteForSeconds(15)} на каждом тике игрока, пока держится эффект
 * «пропитан напалмом». Именно это и было неверно — холодный напалм обжигал так же, как
 * горячий, а эффект не различал их вовсе.
 *
 * <p>Теперь у напалма два состояния и два эффекта, см. {@link CbcGcModMobEffects#NAPALM_SOAKED}
 * и {@link CbcGcModMobEffects#NAPALM_BURNING}. Горение, урон и частицы живут в самом
 * {@link net.mcreator.cbcgc.potion.NapalmBurningMobEffect}, а не здесь: тик эффекта вызывается
 * на каждой живой сущности, и мобы в луже получают урон наравне с игроком. Процедуры остальных
 * веществ раньше слушали {@code PlayerTickEvent} и на мобах не срабатывали вовсе; теперь они
 * переведены на {@code EntityTickEvent}.
 *
 * <p>Смывать напалм по-прежнему нужно моющим средством — см. {@link DetergentEffectsProcedure}.
 */
@net.neoforged.fml.common.EventBusSubscriber
public class NapalmEffectsProcedure {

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
        // намеренно пусто: см. javadoc класса
    }
}