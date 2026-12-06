package net.mcreator.cbcgc.fluid;

/**
 * Чистая математика газового поля: координаты ячеек, распад, плавучесть, цвет дыма.
 *
 * <p>Вынесено из {@link CbcGcGasField}, чтобы правила проверялись JUnit-тестом без мира.
 * Сам мир, блоки и сущности остаются в {@code CbcGcGasField}.
 */
public final class CbcGcGasMath {

    /** Верхняя граница концентрации одного вещества в одной ячейке. */
    public static final float MAX_CONCENTRATION = 1.0F;

    /** Ниже этого значения вещество считается исчезнувшим. */
    public static final float MIN_CONCENTRATION = 0.001F;

    /**
     * Ниже этой высоты ветер не двигает газ.
     *
     * <p>Под землёй и в шахтах ветра нет: иначе выстрел в туннель «сдувало» бы в сторону
     * так же, как на поверхности, и газ уходил бы из закрытой комнаты сквозь стены
     * по ветру. 62 — уровень моря, граница между подземельем и открытым небом.
     */
    public static final int WIND_MIN_HEIGHT = 62;

    /**
     * Сила ветра для ячейки на высоте {@code blockY}.
     *
     * @param blockY       нижняя координата ячейки по Y
     * @param windStrength сила ветра из {@link CbcGcWind}
     * @return {@code 0}, если ячейка ниже {@link #WIND_MIN_HEIGHT}, иначе исходная сила
     */
    public static double windStrengthAt(int blockY, double windStrength) {
        return blockY < WIND_MIN_HEIGHT ? 0.0D : windStrength;
    }

    public static int cellCoord(int blockCoord, int cellSize) {
        return Math.floorDiv(blockCoord, cellSize);
    }

    public static int cellOrigin(int cellCoord, int cellSize) {
        return cellCoord * cellSize;
    }

    /**
     * Во сколько раз падает концентрация за интервал.
     *
     * @param intervalTicks   тиков между обновлениями
     * @param halfLifeSeconds период полураспада
     * @param multiplier      конфиг-множитель: больше — газ живёт дольше
     */
    public static float decayFactor(int intervalTicks, float halfLifeSeconds, float multiplier) {
        float halfLifeTicks = Math.max(1.0F, halfLifeSeconds * 20.0F * multiplier);
        return (float) Math.pow(0.5D, intervalTicks / halfLifeTicks);
    }

    public static float clampConcentration(float concentration) {
        if (concentration <= 0.0F) {
            return 0.0F;
        }
        return Math.min(MAX_CONCENTRATION, concentration);
    }

    /**
     * Направление плавучести: {@code -1} — вверх, {@code +1} — вниз, {@code 0} — нейтрально.
     *
     * <p>Значения — химическая прикидка, а не точный расчёт: метан и кислород легче воздуха,
     * хлор и фосген тяжелее. Список намеренно короткий, остальные газы ведут себя нейтрально.
     */
    public static float buoyancyOf(String agentKey) {
        if (agentKey == null) {
            return 0.0F;
        }
        return switch (agentKey) {
            case "methane", "oxygen", "carbon_monoxide", "hydrogen_cyanide" -> -1.0F;
            case "chlorine", "phosgene", "mustard_gas", "chlorine_cyanide", "chloroform" -> 1.0F;
            default -> 0.0F;
        };
    }

    /**
     * Период полураспада в секундах.
     *
     * <p>Летучие газы уходят быстро, тяжёлые боевые вещества держатся дольше. Это база;
     * конфиг-множитель {@code decayMultiplier} масштабирует её целиком.
     */
    public static float halfLifeSeconds(String agentKey) {
        if (agentKey == null) {
            return 15.0F;
        }
        return switch (agentKey) {
            case "chlorine", "hydrogen_cyanide", "carbon_monoxide", "methane", "oxygen" -> 8.0F;
            case "phosgene", "chlorine_cyanide", "mustard_gas" -> 20.0F;
            case "sulfuric_acid", "peracetic_acid" -> 12.0F;
            default -> 15.0F;
        };
    }

    /**
     * Множитель диффузии для вещества: примерно на сколько блоков дальше оно уходит.
     *
     * <p>Это не жёсткий радиус, а коэффициент скорости распространения. При радиусе
     * порядка 15–20 блоков множитель 1.35–1.7 даёт прибавку примерно 2–4 блока, как и
     * просили. Лёгкие газы уходят дальше, тяжёлые и кислотные пары — меньше.
     */
    public static float spreadMultiplier(String agentKey) {
        if (agentKey == null) {
            return 1.35F;
        }
        return switch (agentKey) {
            case "methane", "oxygen", "carbon_monoxide", "hydrogen_cyanide" -> 1.70F;
            case "chlorine", "phosgene" -> 1.40F;
            case "mustard_gas", "chlorine_cyanide" -> 1.35F;
            case "sulfuric_acid", "peracetic_acid" -> 1.25F;
            default -> 1.35F;
        };
    }

    /** Цвет дыма: цвет эффекта, высветленный к белому, чтобы пар не выглядел краской. */
    public static int vaporColor(int color, int whiteningPercent) {
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;
        red += (255 - red) * whiteningPercent / 100;
        green += (255 - green) * whiteningPercent / 100;
        blue += (255 - blue) * whiteningPercent / 100;
        return (red << 16) | (green << 8) | blue;
    }

    private CbcGcGasMath() {
    }
}
