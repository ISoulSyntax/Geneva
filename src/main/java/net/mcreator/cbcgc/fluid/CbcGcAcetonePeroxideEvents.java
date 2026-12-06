package net.mcreator.cbcgc.fluid;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.mcreator.cbcgc.potion.AcetonePeroxideMobEffect;

/**
 * Ацетонпероксид на человеке срабатывает от удара.
 *
 * <p>Отдельный класс, а не ещё один метод в {@link CbcGcIgnitionReactions}, потому что
 * подписаться на событие и решить, что с ним делать, — разные вещи: здесь только
 * переадресация, а правило живёт в самом веществе.
 *
 * <h2>Почему именно это событие</h2>
 * <p>Удар — это событие, а не состояние, и ловить его надо событием. Ожидание конца тика
 * сущности означало бы двадцать проверок в секунду по каждой облитой цели, и ни одна из них
 * не отличалась бы от остальных: заранее узнать, в какой тик прилетит, нельзя.
 *
 * <p>Событие приходит <b>до</b> обработки урона — до брони, до зелий, до уменьшения. Это
 * правильно и по смыслу вещества: ацетонпероксид взрывается от самого удара, а не от того,
 * сколько от него осталось. Облитый ацетонпероксидом человек в полном алмазном бронежилете
 * подрывается так же, как и без него, — броня защищает от следствия, но не от причины.
 *
 * <p>Побочное следствие того же выбора: урон от взрыва — тоже удар, и облитый человек
 * подрывается от первого попавшего взрыва, а не от своего собственного. Раньше это было бы
 * ошибкой, но не здесь: вещество, взрывающееся от удара, обязано реагировать и на взрыв,
 * иначе укрыться от него было бы нечем.
 */
@EventBusSubscriber
public final class CbcGcAcetonePeroxideEvents {

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        LivingEntity entity = event.getEntity();

        // Событие не отменяется и урон не обнуляется. Отменять здесь нечего: урон пришёл
        // извне и по делу, а собственная детонация — это отдельный взрыв, посчитанный
        // отдельно. Съесть же урон было бы прямо-таки подло: облитый ацетонпероксидом
        // человек оказался бы неуязвим ровно в тот момент, когда вещество на нём
        // срабатывает.
        AcetonePeroxideMobEffect.detonateIfSoaked(level, entity);
    }

    private CbcGcAcetonePeroxideEvents() {
    }
}
