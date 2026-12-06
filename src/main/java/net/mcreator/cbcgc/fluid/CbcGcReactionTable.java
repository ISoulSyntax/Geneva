package net.mcreator.cbcgc.fluid;

import java.util.List;
import java.util.Set;

/**
 * Таблица мгновенных реакций между разлитыми жидкостями.
 *
 * <p>Класс намеренно не знает ни про блоки, ни про мир: только ключи веществ, продукт и
 * вид эффекта. Благодаря этому таблицу можно проверять обычным JUnit-тестом, не поднимая
 * игру, а реализация ({@link CbcGcInstantReactions}) остаётся тонкой.
 *
 * <p>Порядок веществ в паре не важен: {@link Reaction#matches(String, String)} принимает оба
 * направления. В мире реакцию запускает случайный тик любого из двух блоков, поэтому
 * «кислота притекла к отбеливателю» и «отбеливатель притёк к кислоте» должны работать
 * одинаково.
 */
public final class CbcGcReactionTable {

    /** Что происходит помимо замены жидкости. */
    public enum Kind {
        /** Нейтрализация: продукт, немного пара и шипение. */
        NEUTRALIZE,
        /** Дегазация: продукт и шипение, без токсичного облака. */
        DECONTAMINATE,
        /** Выделение хлора: продукт и токсичное облако. */
        CHLORINE
    }

    /**
     * Одна реакция.
     *
     * @param first      первое вещество пары
     * @param second     второе вещество пары
     * @param productKey вещество, в которое превращаются оба блока
     * @param kind       визуальный/токсический эффект
     */
    public record Reaction(String first, String second, String productKey, Kind kind) {

        public boolean matches(String a, String b) {
            return (first.equals(a) && second.equals(b))
                    || (first.equals(b) && second.equals(a));
        }

        public boolean involves(String key) {
            return first.equals(key) || second.equals(key);
        }
    }

    /**
     * Кислоты, которые реагируют с щёлочью и отбеливателем.
     *
     * <p>Серная и надуксусная — боевые вещества этого мода; соляная добавлена потому, что
     * она тоже разлита в мире и с отбеливателем даёт тот же хлор. Список не выводится из
     * реестра намеренно: реакция — это химическое правило, а не свойство любого вещества.
     */
    private static final List<String> ACIDS = List.of(
            "sulfuric_acid",
            "peracetic_acid",
            "hydrochloric_acid");

    /** Все пары. Порядок в списке не важен. */
    public static final List<Reaction> ALL = List.of(
            // Кислота + щёлочь: нейтрализация, продукт безопасен.
            new Reaction("sulfuric_acid", "sodium_hydroxide", "neutralized_acid", Kind.NEUTRALIZE),
            new Reaction("peracetic_acid", "sodium_hydroxide", "neutralized_acid", Kind.NEUTRALIZE),
            new Reaction("hydrochloric_acid", "sodium_hydroxide", "neutralized_acid", Kind.NEUTRALIZE),
            // Кислота + отбеливатель: хлор, это уже не просто нейтрализация.
            new Reaction("sulfuric_acid", "bleach", "salt_water", Kind.CHLORINE),
            new Reaction("peracetic_acid", "bleach", "salt_water", Kind.CHLORINE),
            new Reaction("hydrochloric_acid", "bleach", "salt_water", Kind.CHLORINE),
            // Иприт + отбеливатель: дегазация без токсичного облака.
            new Reaction("mustard_gas", "bleach", "salt_water", Kind.DECONTAMINATE));

    /** Ключи, которые вообще могут запускать реакцию. Нужен для дешёвого раннего выхода. */
    private static final Set<String> REACTIVE = Set.of(
            "sulfuric_acid",
            "peracetic_acid",
            "hydrochloric_acid",
            "sodium_hydroxide",
            "bleach",
            "mustard_gas");

    /** Реакция для пары или {@code null}, если эти вещества друг с другом не реагируют. */
    public static Reaction find(String a, String b) {
        if (a == null || b == null) {
            return null;
        }
        for (Reaction reaction : ALL) {
            if (reaction.matches(a, b)) {
                return reaction;
            }
        }
        return null;
    }

    /** Может ли вещество участвовать хоть в одной реакции. */
    public static boolean isReactive(String key) {
        return key != null && REACTIVE.contains(key);
    }

    /** Кислоты, которые реагируют с щёлочью и отбеливателем. */
    public static List<String> acids() {
        return ACIDS;
    }

    private CbcGcReactionTable() {
    }
}
