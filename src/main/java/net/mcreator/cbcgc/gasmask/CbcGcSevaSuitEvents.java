package net.mcreator.cbcgc.gasmask;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Дыхание под водой в костюме S.E.V.A. и уборка накопителя воздуха.
 *
 * <p>Полный сет с заряженным баллоном — замкнутый контур: под водой игрок дышит из
 * баллона так же, как водолаз в медном шлеме Create. Расход тот же, что и в облаке —
 * 1.5 воздуха в секунду, см. {@link CbcGcBacktankAir}. Остаток воздуха игроку не
 * показывает Create: его плашка читает только свой медный баллон, поэтому рисует её
 * наш клиент, {@code CbcGcBacktankAirClient}.
 *
 * <p>Событие приходит на обеих сторонах (у Create так же): клиент только разрешает
 * дыхание, чтобы предсказание утопления не мигало, а списывает воздух исключительно
 * сервер — иначе накопленная дробь разошлась бы с настоящим запасом.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID)
public final class CbcGcSevaSuitEvents {

    private CbcGcSevaSuitEvents() {
    }

    @SubscribeEvent
    public static void onLivingBreathe(LivingBreatheEvent event) {
        LivingEntity entity = event.getEntity();

        if (!CbcGcSevaSuit.isWearingFullSet(entity)) {
            return;
        }
        // Уже может дышать (зелье, например) — баллон не трогаем.
        if (event.canBreathe()) {
            return;
        }

        ItemStack tank = CbcGcSevaSuit.findTank(entity);
        if (!CbcGcSevaSuit.isSealed(entity, tank)) {
            return;
        }

        if (!entity.level().isClientSide()) {
            // Событие приходит каждый тик, но расход считается по игровому времени:
            // если в этом же тике игрока уже проверяло газовое поле, второй раз воздух
            // не спишется (см. CbcGcBacktankAir.consumePassive).
            CbcGcBacktankAir.consumePassive(entity, tank, CbcGcBacktankAir.SEVA_MILLI_PER_TICK);
            CbcGcSevaSuit.storeTank(entity, tank);
        }

        event.setCanBreathe(true);
        event.setRefillAirAmount(entity.getMaxAirSupply());
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        CbcGcBacktankAir.forget(event.getEntity().getUUID());
    }
}
