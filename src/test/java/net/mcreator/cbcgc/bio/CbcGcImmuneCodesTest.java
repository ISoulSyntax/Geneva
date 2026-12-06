package net.mcreator.cbcgc.bio;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcImmuneCodesTest {
    @Test void unorderedCodesAndVaccinatedPairs() {
        var immune = List.of(0, 1, 2, 3, 4, 5);
        assertEquals(100, CbcGcImmuneCodes.protectionPercent(immune, List.of(4, 0, 3, 2, 1)));
        assertEquals(40, CbcGcImmuneCodes.protectionPercent(immune, List.of(5, 0, 6, 7, 8)));
        assertEquals(75, CbcGcImmuneCodes.protectionPercent(immune, List.of(0, 1, 2, 24)));
    }

    @Test void codesAreUniqueAndBounded() {
        var code = CbcGcImmuneCodes.generate(new Random(42), 5);
        assertTrue(CbcGcImmuneCodes.valid(code, 5, 5));
        assertFalse(CbcGcImmuneCodes.valid(List.of(0, 0, 1, 2, 3), 5, 5));
        assertThrows(IllegalArgumentException.class,
                () -> CbcGcImmuneCodes.protectionPercent(List.of(0, 1, 2, 3, 4), List.of(25)));
        assertEquals("a1", CbcGcImmuneCodes.pairName(0));
        assertEquals("e5", CbcGcImmuneCodes.pairName(24));
    }
}
