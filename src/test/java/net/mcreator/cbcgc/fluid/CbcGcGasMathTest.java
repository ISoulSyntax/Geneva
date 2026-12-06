package net.mcreator.cbcgc.fluid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Чистая математика газового поля.
 */
class CbcGcGasMathTest {

    @Test
    void cellCoordinatesFloorCorrectlyForNegativeWorlds() {
        assertEquals(0, CbcGcGasMath.cellCoord(0, 4));
        assertEquals(0, CbcGcGasMath.cellCoord(3, 4));
        assertEquals(1, CbcGcGasMath.cellCoord(4, 4));
        assertEquals(-1, CbcGcGasMath.cellCoord(-1, 4));
        assertEquals(-1, CbcGcGasMath.cellCoord(-4, 4));
        assertEquals(-2, CbcGcGasMath.cellCoord(-5, 4));

        assertEquals(-4, CbcGcGasMath.cellOrigin(-1, 4));
        assertEquals(0, CbcGcGasMath.cellOrigin(0, 4));
    }

    @Test
    void decayReachesHalfAfterOneHalfLife() {
        // 1 секунда полураспада = 20 тиков; один интервал 20 тиков = ровно половина.
        assertEquals(0.5F, CbcGcGasMath.decayFactor(20, 1.0F, 1.0F), 0.0001F);
        // Два интервала — четверть.
        assertEquals(0.25F, CbcGcGasMath.decayFactor(40, 1.0F, 1.0F), 0.0001F);
        // Множитель 2 продлевает жизнь вдвое: 20 тиков при полураспаде 2 с = sqrt(0.5).
        assertEquals((float) Math.sqrt(0.5D), CbcGcGasMath.decayFactor(20, 1.0F, 2.0F),
                0.0001F);
    }

    @Test
    void concentrationIsClamped() {
        assertEquals(0.0F, CbcGcGasMath.clampConcentration(-1.0F));
        assertEquals(0.4F, CbcGcGasMath.clampConcentration(0.4F));
        assertEquals(1.0F, CbcGcGasMath.clampConcentration(2.0F));
    }

    @Test
    void buoyancyKnowsLightAndHeavyGases() {
        assertTrue(CbcGcGasMath.buoyancyOf("methane") < 0.0F);
        assertTrue(CbcGcGasMath.buoyancyOf("oxygen") < 0.0F);
        assertTrue(CbcGcGasMath.buoyancyOf("chlorine") > 0.0F);
        assertTrue(CbcGcGasMath.buoyancyOf("phosgene") > 0.0F);
        assertEquals(0.0F, CbcGcGasMath.buoyancyOf("sulfuric_acid"));
        assertEquals(0.0F, CbcGcGasMath.buoyancyOf(null));
        assertTrue(CbcGcGasMath.halfLifeSeconds("chlorine")
                < CbcGcGasMath.halfLifeSeconds("mustard_gas"));
    }

    @Test
    void spreadMultiplierDependsOnSubstance() {
        assertTrue(CbcGcGasMath.spreadMultiplier("methane")
                > CbcGcGasMath.spreadMultiplier("sulfuric_acid"));
        assertTrue(CbcGcGasMath.spreadMultiplier("chlorine") >= 1.3F);
        assertEquals(1.35F, CbcGcGasMath.spreadMultiplier(null), 0.0001F);
        assertEquals(1.35F, CbcGcGasMath.spreadMultiplier("unknown"), 0.0001F);
    }

    @Test
    void windIsCalmBelowSeaLevel() {
        assertEquals(0.0D, CbcGcGasMath.windStrengthAt(61, 5.0D));
        assertEquals(0.0D, CbcGcGasMath.windStrengthAt(-20, 5.0D));
        assertEquals(5.0D, CbcGcGasMath.windStrengthAt(62, 5.0D));
        assertEquals(5.0D, CbcGcGasMath.windStrengthAt(120, 5.0D));
        assertEquals(0.0D, CbcGcGasMath.windStrengthAt(120, 0.0D));
        assertEquals(62, CbcGcGasMath.WIND_MIN_HEIGHT);
    }

    @Test
    void vaporColorWhitensTowardsWhite() {
        int white = CbcGcGasMath.vaporColor(0x000000, 100);
        assertEquals(0xFFFFFF, white);

        int unchanged = CbcGcGasMath.vaporColor(0x336699, 0);
        assertEquals(0x336699, unchanged);

        int lightened = CbcGcGasMath.vaporColor(0x000000, 50);
        assertEquals(0x7F7F7F, lightened);
    }
}
