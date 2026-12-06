package net.mcreator.cbcgc.fluid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Таблица реакций — чистые правила, без мира и без Minecraft.
 */
class CbcGcReactionTableTest {

    @Test
    void acidAndBaseNeutralize() {
        CbcGcReactionTable.Reaction reaction =
                CbcGcReactionTable.find("sulfuric_acid", "sodium_hydroxide");

        assertNotNull(reaction);
        assertEquals("neutralized_acid", reaction.productKey());
        assertEquals(CbcGcReactionTable.Kind.NEUTRALIZE, reaction.kind());
    }

    @Test
    void pairOrderDoesNotMatter() {
        CbcGcReactionTable.Reaction straight =
                CbcGcReactionTable.find("sulfuric_acid", "bleach");
        CbcGcReactionTable.Reaction reversed =
                CbcGcReactionTable.find("bleach", "sulfuric_acid");

        assertEquals(straight, reversed);
    }

    @Test
    void everyAcidWithBleachReleasesChlorine() {
        for (String acid : CbcGcReactionTable.acids()) {
            CbcGcReactionTable.Reaction reaction =
                    CbcGcReactionTable.find(acid, "bleach");

            assertNotNull(reaction, acid + " + bleach must react");
            assertEquals(CbcGcReactionTable.Kind.CHLORINE, reaction.kind(),
                    acid + " + bleach must release chlorine");
            assertEquals("salt_water", reaction.productKey());
        }
    }

    @Test
    void mustardGasIsDecontaminatedByBleach() {
        CbcGcReactionTable.Reaction reaction =
                CbcGcReactionTable.find("mustard_gas", "bleach");

        assertNotNull(reaction);
        assertEquals(CbcGcReactionTable.Kind.DECONTAMINATE, reaction.kind());
        assertEquals("salt_water", reaction.productKey());
    }

    @Test
    void unrelatedPairsDoNothing() {
        assertNull(CbcGcReactionTable.find("water", "bleach"));
        assertNull(CbcGcReactionTable.find("sulfuric_acid", "water"));
        assertNull(CbcGcReactionTable.find("mustard_gas", "sodium_hydroxide"));
        assertNull(CbcGcReactionTable.find(null, "bleach"));
        assertNull(CbcGcReactionTable.find("bleach", null));
    }

    @Test
    void reactiveSetMatchesTheTable() {
        for (CbcGcReactionTable.Reaction reaction : CbcGcReactionTable.ALL) {
            assertTrue(CbcGcReactionTable.isReactive(reaction.first()), reaction.first());
            assertTrue(CbcGcReactionTable.isReactive(reaction.second()), reaction.second());
        }
        assertFalse(CbcGcReactionTable.isReactive("water"));
        assertFalse(CbcGcReactionTable.isReactive("napalm"));
        assertFalse(CbcGcReactionTable.isReactive(null));
    }
}
