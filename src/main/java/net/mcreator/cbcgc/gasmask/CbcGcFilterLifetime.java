package net.mcreator.cbcgc.gasmask;

/**
 * Чистая арифметика остатка фильтра.
 *
 * <p>Вынесена из {@link CbcGcInstalledFilter} отдельным классом: тот при загрузке тянет
 * {@code ItemStack.CODEC} и реестры Minecraft, которые в обычном JUnit-процессе без FML не
 * поднимаются. Здесь только числа, поэтому правила проверяются unit-тестом, а компонент на
 * реальном предмете — GameTest-ом.
 */
public final class CbcGcFilterLifetime {

    public static int remainingTicks(int maxDamage, int damage) {
        return Math.max(0, maxDamage - damage);
    }

    public static int remainingSeconds(int maxDamage, int damage) {
        return remainingTicks(maxDamage, damage) / 20;
    }

    /**
     * Сколько тиков ресурса списать за прошедшее с прошлого тика время.
     *
     * <p>Ровно один тик за тик: фильтр не должен ускорять расход из-за нескольких
     * веществ в ячейке или повторных проверок. Длинный пропуск (лаг сервера, сон)
     * ограничен секундой, чтобы фильтр не сгорал пачкой.
     */
    public static int passiveTicks(long elapsedTicks) {
        return (int) Math.min(Math.max(0L, elapsedTicks), 20L);
    }

    private CbcGcFilterLifetime() {
    }
}
