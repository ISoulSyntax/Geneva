package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.mcreator.cbcgc.item.CbcGcHazmatSuitItem;
import net.mcreator.cbcgc.item.CbcGcGasFilterItem;
import net.mcreator.cbcgc.item.CbcGcSevaSuitItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

/**
 * Урон от «пропитан серной кислотой».
 *
 * <h2>Почему каждые полсекунды, а не случайно каждый тик</h2>
 * <p>Раньше здесь стоял бросок 12% на тик: урон был рваным, а «1.5 сердца в секунду»
 * из него не читалось. Теперь каждые 10 тиков наносится ровно 3.0 урона (1.5 сердца)
 * и одновременно разъедается снаряжение.
 *
 * <h2>Броня и предметы в руках</h2>
 * <p>Кислота разъедает снаряжение: по 20 единиц прочности каждые 10 тиков.
 * Обе руки проверяются вместе с бронёй: инструменты и оружие чужих модов работают
 * через обычный API прочности, без зависимости от конкретного мода. Фильтры,
 * ОЗК и S.E.V.A. исключены независимо от слота.
 * ОЗК кислотой не берётся — иначе костюм, который должен защищать, сгорал бы быстрее, чем
 * успевал помочь.
 */
@net.neoforged.fml.common.EventBusSubscriber
public class SulfuricAcidEffectProcedure {

    /** Каждые полсекунды, то есть два удара в секунду. */
    private static final int DAMAGE_PERIOD = 10;

    /** 3.0 урона = 1.5 сердца за удар (три сердца в секунду при двух ударах). */
    private static final float DAMAGE = 3.0F;

    /** Прочность, которую теряет каждый предмет снаряжения за один удар. */
    private static final int EQUIPMENT_DAMAGE = 20;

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
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        if (!living.hasEffect(CbcGcModMobEffects.SULFURIC_ACID_SOAKED)) {
            return;
        }
        if (living.tickCount % DAMAGE_PERIOD != 0) {
            return;
        }
        if (world instanceof Level level) {
            living.hurt(CbcGcDamageTypes.corrosive(level), DAMAGE);
            damageEquipment(living);
        }
    }

    private static void damageEquipment(LivingEntity entity) {
        for (EquipmentSlot slot : new EquipmentSlot[]{
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem()) {
                continue;
            }
            // ОЗК кислотой не берётся; S.E.V.A. — тоже: костюм, который защищает от
            // серной кислоты любой глубины, не может растворяться от неё же.
            if (stack.getItem() instanceof CbcGcHazmatSuitItem
                || stack.getItem() instanceof CbcGcSevaSuitItem
                || stack.getItem() instanceof CbcGcGasFilterItem) {
                continue;
            }
            stack.hurtAndBreak(EQUIPMENT_DAMAGE, entity, slot);
        }
    }
}
