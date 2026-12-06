package net.mcreator.cbcgc.bio;

import java.util.Locale;

/**
 * Тип патогена, который собирают в био-верстаке.
 *
 * <p>У каждого типа своё строение и свой набор модулей (см. {@code VIRUS_CONSTRUCTOR.md}).
 * Сейчас реализован только вирус: остальные типы открывают пустую страницу, но выбор
 * уже хранится в block entity и переживает перезагрузку мира — чтобы модули и шасси
 * добавлялись без миграции данных.
 */
public enum CbcGcPathogenType {

    VIRUS(true),
    BACTERIA(false),
    FUNGUS(false),
    PARASITE(false),
    PRION(false),
    NANOVIRUS(false);

    private final boolean implemented;

    CbcGcPathogenType(boolean implemented) {
        this.implemented = implemented;
    }

    /** Реализован ли конструктор для этого типа. */
    public boolean implemented() {
        return implemented;
    }

    public String translationKey() {
        return "type.cbc_gc." + name().toLowerCase(Locale.ROOT);
    }

    public static CbcGcPathogenType byIndex(int index) {
        CbcGcPathogenType[] values = values();
        return index >= 0 && index < values.length ? values[index] : VIRUS;
    }

    public int index() {
        return ordinal();
    }
}
