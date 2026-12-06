package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.item.CbcGcChassisItem.SlotType;

/**
 * Числовые модификаторы строения патогена.
 *
 * <p>Один источник правды: те же значения читает {@link CbcGcPathogenStats} и
 * подсказка предмета {@code CbcGcChassisItem}, поэтому тултип всегда совпадает
 * с реальным расчётом статов.
 */
public final class CbcGcChassisModifiers {

    /**
     * @param threshold      прибавка к порогу модулей
     * @param incubation     множитель инкубации
     * @param replication    множитель репликации
     * @param environment    прибавка к стабильности среды
     * @param immune         прибавка к иммунной маскировке
     * @param drug           прибавка к устойчивости к препаратам
     * @param mutation       множитель мутации
     * @param capsHardLimit  жёсткий предел порога модулей (5)
     */
    public record Modifiers(
            int threshold,
            double incubation,
            double replication,
            int environment,
            int immune,
            int drug,
            double mutation,
            boolean capsHardLimit
    ) {
        public static final Modifiers NONE =
                new Modifiers(0, 1.0, 1.0, 0, 0, 0, 1.0, false);
    }

    public static Modifiers of(SlotType slot, String variant) {
        if (variant == null || variant.isEmpty()) {
            return Modifiers.NONE;
        }
        return switch (slot.name()+":"+variant) {
            case "GENOME:dsdna" -> new Modifiers(4, 1.5, 1.0, 0, 15, 0, 0.2, false);
            case "GENOME:ssdna" -> new Modifiers(-2, 1.0, 1.3, -15, 40, 0, 1.0, false);
            case "GENOME:dsrna" -> new Modifiers(0, 1.0, 1.0, 25, 0, 0, 1.3, false);
            case "GENOME:ssrna_plus" -> new Modifiers(-2, 0.0, 1.0, 20, -25, 0, 1.8, false);
            case "GENOME:ssrna_minus" -> new Modifiers(-1, 1.0, 1.0, 20, 45, 0, 1.08, false);
            case "GENOME:ssrna_rt" -> new Modifiers(-3, 2.0, 1.0, 50, 0, 0, 1.0, false);
            case "CAPSID:icosahedral" -> new Modifiers(0, 1.0, 1.0, 35, 0, 0, 1.0, true);
            case "CAPSID:helical" -> new Modifiers(0, 1.0, 1.0, -15, 25, 0, 1.0, false);
            case "CAPSID:bullet" -> new Modifiers(0, 1.0, 1.0, -40, 30, 0, 1.0, false);
            case "CAPSID:brick" -> new Modifiers(4, 1.0, 1.25, 0, 0, 0, 1.0, false);
            case "CAPSID:conical" -> new Modifiers(0, 2.5, 0.6, 40, 25, 0, 1.0, false);
            case "CAPSID:pleomorphic" -> new Modifiers(0, 1.0, 1.0, -20, 20, 0, 1.15, false);
            case "ENVELOPE:naked" -> new Modifiers(0, 0.6, 1.0, 50, -30, 0, 1.0, false);
            case "ENVELOPE:lipid" -> new Modifiers(0, 1.0, 1.15, -60, 40, 0, 1.0, false);
            case "ENVELOPE:double_layer" -> new Modifiers(-2, 1.0, 0.65, 75, 0, 0, 1.0, false);
            case "ENVELOPE:pseudo" -> new Modifiers(0, 1.0, 0.7, 50, 35, 0, 1.0, false);
            case "SURFACE:enzymatic" -> new Modifiers(0, 0.75, 1.25, 0, 0, -20, 1.0, false);
            case "SURFACE:double_lock" -> new Modifiers(0, 1.15, 1.0, 0, 45, 0, 1.0, false);
            case "SURFACE:glycan" -> new Modifiers(0, 1.0, 0.75, 0, 35, 0, 1.0, false);
            default -> Modifiers.NONE;
        };
    }

    public static int compatibilityDelta(SlotType slot,String variant) {
        return switch(slot.name()+":"+variant) {
            case "GENOME:dsrna", "SURFACE:classic" -> -2;
            case "CAPSID:brick", "CAPSID:pleomorphic" -> -1;
            case "SURFACE:double_lock" -> 1;
            case "SURFACE:glycan" -> 2;
            default -> 0;
        };
    }

    private CbcGcChassisModifiers() {
    }
}
