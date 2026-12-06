package net.mcreator.cbcgc.gasmask;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Арифметика остатка фильтра — чистые числа, без Minecraft.
 *
 * <p>Сам компонент на реальном предмете (defensive copy, {@code withDamage}) проверяется
 * GameTest-ом {@code filterDurabilityCountsDown}: там реестры уже подняты игрой.
 */
class CbcGcFilterLifetimeTest {

    private static final int LIFETIME = 3600;

    @Test
    void freshFilterHasFullLifetime() {
        assertEquals(LIFETIME, CbcGcFilterLifetime.remainingTicks(LIFETIME, 0));
        assertEquals(180, CbcGcFilterLifetime.remainingSeconds(LIFETIME, 0));
    }

    @Test
    void damageIsSubtractedFromRemainingLifetime() {
        assertEquals(1800, CbcGcFilterLifetime.remainingTicks(LIFETIME, 1800));
        assertEquals(90, CbcGcFilterLifetime.remainingSeconds(LIFETIME, 1800));
    }

    @Test
    void overdamageClampsToZeroInsteadOfGoingNegative() {
        assertEquals(0, CbcGcFilterLifetime.remainingTicks(LIFETIME, LIFETIME));
        assertEquals(0, CbcGcFilterLifetime.remainingTicks(LIFETIME, 5000));
        assertEquals(0, CbcGcFilterLifetime.remainingSeconds(LIFETIME, 5000));
    }

    @Test
    void secondsAreWholeTicksDividedByTwenty() {
        assertEquals(1, CbcGcFilterLifetime.remainingSeconds(LIFETIME, LIFETIME - 20));
        assertEquals(0, CbcGcFilterLifetime.remainingSeconds(LIFETIME, LIFETIME - 1));
    }

    @Test
    void passiveDrainIsOneTickPerTick() {
        assertEquals(1, CbcGcFilterLifetime.passiveTicks(1));
        assertEquals(20, CbcGcFilterLifetime.passiveTicks(20));
    }

    @Test
    void longPauseIsCappedAtOneSecond() {
        assertEquals(20, CbcGcFilterLifetime.passiveTicks(200));
        assertEquals(0, CbcGcFilterLifetime.passiveTicks(0));
        assertEquals(0, CbcGcFilterLifetime.passiveTicks(-5));
    }
}
