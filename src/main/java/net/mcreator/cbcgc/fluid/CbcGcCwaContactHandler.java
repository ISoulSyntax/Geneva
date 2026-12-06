package net.mcreator.cbcgc.fluid;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Мост между тиком сущности и логикой отравляющих веществ.
 *
 * <p>Вся смысловая нагрузка лежит в {@link CbcGcCwaFluids}; здесь только подписка на событие
 * и экономия: игрок проверяется каждый тик, мобы и прочие сущности — каждый десятый, потому
 * что лужа отравляет их и на бегу, и эффект всё равно держится секунды.
 *
 * <p>Порядок трёх вызовов важен, и он не переставляется: сперва
 * {@code onEntityDisturbance} спрашивает, не задел ли кто-то ацетонпероксид, потом
 * {@code checkEntity} накладывает вещество из блока под ногами, и только потом
 * {@code checkIgnition} решает, что с уже наложенным поджогом делать. Наоборот вышло бы
 * так, что пропитка успела бы наложиться поверх горения и погасить его тем же тиком; если
 * же возмущение спрашивать после наложения, то человек, потревоживший ацетонпероксид
 * ногами, получил бы его на одежду за мгновение до собственного взрыва.
 */
@EventBusSubscriber
public class CbcGcCwaContactHandler {

    private static final int MOB_CHECK_INTERVAL = 10;

    /**
     * Проверка на возмущение идёт для <b>всех</b> сущностей, а не только для живых и не
     * только для игрока: стрела, брошенный снаряд и падающее тело ацетонпероксид возмущают ничуть
     * не меньше ног, а разницы между живым и неживым для вещества, которое разрушается от
     * толчка, не существует. Мобы при этом всё равно проверяются раз в десять тиков.
     */
    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity == null || entity.level() == null) {
            return;
        }
        boolean frequent = entity instanceof Player || !(entity instanceof LivingEntity)
            || entity.tickCount % MOB_CHECK_INTERVAL == 0;
        if (entity.level() instanceof ServerLevel level) {
            CbcGcIgnitionReactions.onEntityDisturbance(level, entity);
        }
        if (!frequent || !(entity instanceof LivingEntity)) {
            return;
        }
        CbcGcCwaFluids.checkEntity(entity.level(), entity);
        CbcGcCwaFluids.checkIgnition(entity.level(), entity);
    }

    private CbcGcCwaContactHandler() {
    }
}
