package net.mcreator.cbcgc.gasmask;

import net.minecraft.network.chat.Component;

/**
 * Группа веществ, от которой защищает фильтр.
 *
 * <p>Раскладка повторяет классы реальных фильтров, а не удобство игры: кровесворные и
 * неорганические газы, кислоты и раздражители, органические пары, простые газы. Универсальный
 * фильтр закрывает всё сразу и потому стоит отдельно.
 */
public enum CbcGcFilterGroup {

    /** Хлор, фосген, хлорциан, цианводород — класс B. */
    BLOOD("blood"),

    /** Серная и надуксусная кислоты, ацетат и нитрат аммония — класс E/K. */
    ACID("acid"),

    /** Хлороформ, кристалль блю, иприт — класс A. */
    ORGANIC("organic"),

    /** Угарный газ, метан, кислород. */
    SIMPLE("simple"),

    /** Все группы сразу. */
    UNIVERSAL("universal"),
    /** Biological aerosols only; this is not the chemical BLOOD-agent cartridge. */
    BIOLOGICAL("biological");

    private final String id;

    CbcGcFilterGroup(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "filter_group.cbc_gc." + id;
    }

    public Component displayName() {
        return Component.translatable(translationKey());
    }
}
