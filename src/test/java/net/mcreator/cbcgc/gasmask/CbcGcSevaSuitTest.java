package net.mcreator.cbcgc.gasmask;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Арифметика расхода воздуха баллона — чистые числа, без Minecraft.
 *
 * <p>Единица воздуха Create — одна секунда дыхания под водой, поэтому темп расхода
 * задан в «милли-воздухе» на тик, а полный баллон в облаке должен давать ровно
 * документированные минуты. Само списание (копление дробных остатков в статической
 * карте) проверяется GameTest-ом {@code backtankAirDrainsAtDocumentedRates}: там
 * реестры уже подняты игрой.
 */
class CbcGcSevaSuitTest {

    @Test
    void copperDivingSuitDrainsFiveAirPerSecond() {
        // 250 милли/тик × 20 тиков = 5000 милли/с = ровно 5 единиц воздуха в секунду.
        assertEquals(5 * CbcGcBacktankAir.MILLI_PER_AIR,
                CbcGcBacktankAir.DIVING_MILLI_PER_TICK * CbcGcBacktankAir.TICKS_PER_SECOND);
    }

    @Test
    void sevaSuitDrainsOneAndAHalfAirPerSecond() {
        // 75 милли/тик × 20 тиков = 1500 милли/с = ровно 1.5 единицы воздуха в секунду.
        assertEquals(3 * CbcGcBacktankAir.MILLI_PER_AIR / 2,
                CbcGcBacktankAir.SEVA_MILLI_PER_TICK * CbcGcBacktankAir.TICKS_PER_SECOND);
    }

    @Test
    void fullCopperTankLastsThreeMinutesInGas() {
        assertEquals(180,
                CbcGcBacktankAir.secondsForFullTank(CbcGcBacktankAir.DIVING_MILLI_PER_TICK, 900));
    }

    @Test
    void fullSevaTankLastsTenMinutesInGas() {
        assertEquals(600,
                CbcGcBacktankAir.secondsForFullTank(CbcGcBacktankAir.SEVA_MILLI_PER_TICK, 900));
    }

    @Test
    void secondsForFullTankHandlesSmallTanksWithoutRoundingUp() {
        // 100 воздуха при медленном расходе — 66.67 секунды, округляется к 67.
        assertEquals(67,
                CbcGcBacktankAir.secondsForFullTank(CbcGcBacktankAir.SEVA_MILLI_PER_TICK, 100));
    }

    @Test
    void airUnitsConvertToSuitSeconds() {
        // Плашка и тултип показывают время костюма, а не сырые единицы Create:
        // полный баллон S.E.V.A. — ровно 10 минут, медный — 3 минуты.
        assertEquals(600,
                CbcGcBacktankAir.secondsForAir(900, CbcGcBacktankAir.SEVA_MILLI_PER_TICK));
        assertEquals(180,
                CbcGcBacktankAir.secondsForAir(900, CbcGcBacktankAir.DIVING_MILLI_PER_TICK));
        assertEquals(0,
                CbcGcBacktankAir.secondsForAir(0, CbcGcBacktankAir.SEVA_MILLI_PER_TICK));
    }
}
