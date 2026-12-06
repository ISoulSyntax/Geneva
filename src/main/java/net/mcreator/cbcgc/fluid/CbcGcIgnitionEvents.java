package net.mcreator.cbcgc.fluid;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Привязывает взрывы мира к химии веществ.
 *
 * <p>Отдельный класс, а не ещё один метод в {@link CbcGcIgnitionReactions}, потому что
 * подписаться на событие и разбирать, что с ним делать, — разные вещи: здесь только
 * переадресация, всё решение остаётся в механике, где его можно прочитать и понять.
 *
 * <p>Событие ловится одно и то же для всех источников взрывов. У Create: Big Cannons
 * {@code CustomExplosion} лишь наследует ванильный {@code Explosion} и переопределяет
 * разрушение блоков и частицы, но не {@code explode()} — а значит, снаряды присылают то же
 * событие, что и кустарный TNT, и отдельной подписки на мод не требуется.
 */
@EventBusSubscriber
public final class CbcGcIgnitionEvents {

    /**
     * Взрыв определил, кого он заденет.
     *
     * <p>Событие приходит уже после того, как взрыв посчитал поражаемые блоки и сущности, но
     * до того, как мир изменён. Поэтому подрыв лужи не делается прямо здесь, а
     * откладывается на тик — см. {@link CbcGcIgnitionReactions}.
     */
    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            CbcGcIgnitionReactions.onExplosion(level, event.getExplosion());
        }
    }

    private CbcGcIgnitionEvents() {
    }
}
