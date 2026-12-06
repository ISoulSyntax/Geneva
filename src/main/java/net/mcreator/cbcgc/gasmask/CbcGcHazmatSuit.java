package net.mcreator.cbcgc.gasmask;

import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.Set;

/**
 * Защита ОЗК от едких веществ.
 *
 * <h2>Что закрывает костюм</h2>
 * <p>Только кожу и только от кислот и напалма. Дыхание закрывает противогаз с фильтром,
 * это отдельный путь и отдельная проверка.
 *
 * <h2>Почему глубина важна</h2>
 * <p>ОЗК держит первый блок ног: стоишь в луже по щиколотку — костюм цел, вещество до кожи
 * не достаёт. Если вещество накрыло и блок выше (по колено и глубже), костюм уже залит, и
 * защита не работает. Поэтому проверяется не только «надет ли костюм», но и то, что источник
 * находится ровно в блоке ног, а блок над ним уже чист.
 */
public final class CbcGcHazmatSuit {

    /** Вещества, которые ОЗК держит: кислоты и напалм. */
    private static final Set<String> CORROSIVE = Set.of(
        "sulfuric_acid",
        "peracetic_acid",
        "napalm");

    public static boolean isWearingFullSet(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(CbcGcModItems.HAZMAT_SUIT.get())
            && entity.getItemBySlot(EquipmentSlot.LEGS).is(CbcGcModItems.HAZMAT_LEGGINGS.get())
            && entity.getItemBySlot(EquipmentSlot.FEET).is(CbcGcModItems.HAZMAT_BOOTS.get())
            // Шлем ОЗК — это противогаз; он же закрывает дыхание, если в нём есть фильтр.
            && !CbcGcGasMaskFilters.findWornMask(entity).isEmpty();
    }

    /**
     * Защищён ли контактный путь.
     *
     * @param feet   блок ног сущности
     * @param source блок, в котором найдено вещество
     */
    public static boolean protectsFromContact(Level level, LivingEntity entity, BlockPos feet,
                                              BlockPos source, CbcGcCwaFluids.Agent agent,
                                              boolean burning) {
        if (burning) {
            // Горящий напалм — это огонь, а не едкое вещество: костюм от него не спасает.
            return false;
        }
        if (!CORROSIVE.contains(agent.agentKey()) || !isWearingFullSet(entity)) {
            return false;
        }
        // Источник должен быть ровно под ногами: если вещество нашли на уровне глаз или выше,
        // человек уже погружён глубже первого блока ног, и костюм не спасёт.
        if (!source.equals(feet)) {
            return false;
        }
        return !isAgentAt(level, feet.above(), agent);
    }

    private static boolean isAgentAt(Level level, BlockPos pos, CbcGcCwaFluids.Agent agent) {
        return agent.agentKey().equals(CbcGcCwaFluids.agentKeyOf(level.getFluidState(pos)));
    }

    private CbcGcHazmatSuit() {
    }
}
