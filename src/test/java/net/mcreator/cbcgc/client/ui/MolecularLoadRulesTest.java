package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.diagnostic.MolecularLoadRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MolecularLoadRulesTest {
    @Test void boundedDeterministicUnitsChangeWithoutChangingDiseaseState() {
        int early=MolecularLoadRules.units(0,100,100,1000);
        int middle=MolecularLoadRules.units(600,100,100,1000);
        int late=MolecularLoadRules.units(1199,100,100,1000);
        assertTrue(early>0 && middle>early && middle>late);
        assertEquals(middle,MolecularLoadRules.units(600,100,100,1000));
        for(int age=0;age<1500;age++) {
            int units=MolecularLoadRules.units(age,100,100,1000);
            assertTrue(units>=0 && units<=MolecularLoadRules.MAX_UNITS);
        }
    }
    @Test void completedCourseAndBoundaryInputsNeverInventNegativeOrInfiniteLoad() {
        assertEquals(0,MolecularLoadRules.units(1200,100,100,1000));
        assertEquals(0,MolecularLoadRules.units(Long.MAX_VALUE,100,100,1000));
        assertTrue(MolecularLoadRules.units(-1,100,0,1000)>0);
        assertEquals(10_000,MolecularLoadRules.units(100,100,100,1000));
        assertEquals(0,MolecularLoadRules.units(1,0,0,0));
    }
}
