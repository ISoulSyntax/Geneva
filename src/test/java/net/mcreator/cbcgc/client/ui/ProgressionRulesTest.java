package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.bio.CbcGcProgressionRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProgressionRulesTest {
    @Test void learningTakesThreeOnlineHoursAndLowInnateTakesFourTimesLonger() {
        long hour=60*CbcGcProgressionRules.MINUTE;
        assertEquals(1,CbcGcProgressionRules.learning(0,3*hour,20,1),1e-12);
        assertEquals(.25,CbcGcProgressionRules.learning(0,3*hour,19,1),1e-12);
        assertEquals(1,CbcGcProgressionRules.learning(0,12*hour,0,1),1e-12);
        assertEquals(.5,CbcGcProgressionRules.learning(0,3*hour,20,.5),1e-12);
    }
    @Test void deathAndDecayAffectStrengthNotInnatePairs() {
        assertEquals(.55,CbcGcProgressionRules.afterDeath(1),1e-12);
        assertEquals(.22,CbcGcProgressionRules.afterDeath(.4),1e-12);
        assertEquals(.5,CbcGcProgressionRules.decay(1,CbcGcProgressionRules.MEMORY_HALF_LIFE),1e-12);
        assertEquals(.25,CbcGcProgressionRules.decay(1,2*CbcGcProgressionRules.MEMORY_HALF_LIFE),1e-12);
        assertEquals(1,CbcGcProgressionRules.decay(1,0),1e-12);
    }
    @Test void symptomDelaysAndRiseAreStableAndModuleModified() {
        for(long seed=-20;seed<20;seed++)for(int i=0;i<23;i++) {
            long delay=CbcGcProgressionRules.delay(seed,i,i%3,0);
            assertTrue(delay>=3*CbcGcProgressionRules.MINUTE && delay<=15*CbcGcProgressionRules.MINUTE);
            assertEquals(delay,CbcGcProgressionRules.delay(seed,i,i%3,0));
            assertEquals(Math.round(delay*.5),CbcGcProgressionRules.delay(seed,i,i%3,5));
            long rise=CbcGcProgressionRules.rise(seed,i,0);
            assertTrue(rise>=40*CbcGcProgressionRules.MINUTE && rise<=80*CbcGcProgressionRules.MINUTE);
            assertTrue(CbcGcProgressionRules.rise(seed,i,5)>rise);
        }
    }
    @Test void progressionAndProtectionAreSmoothWithSeparateLevelHysteresis() {
        long minute=CbcGcProgressionRules.MINUTE;
        assertEquals(0,CbcGcProgressionRules.expression(5*minute,6*minute,40*minute,0));
        assertEquals(1,CbcGcProgressionRules.expression(100*minute,6*minute,40*minute,0));
        assertEquals(0,CbcGcProgressionRules.expression(100*minute,6*minute,40*minute,1));
        assertTrue(CbcGcProgressionRules.expression(20*minute,6*minute,40*minute,.5)
                <CbcGcProgressionRules.expression(20*minute,6*minute,40*minute,0));
        assertEquals(0,CbcGcProgressionRules.level(.5,0,5));
        assertEquals(1,CbcGcProgressionRules.level(.5,1,5));
        assertEquals(0,CbcGcProgressionRules.level(.3,1,5));
        assertEquals(5,CbcGcProgressionRules.level(10,0,5));
    }
    @Test void clearanceRequiresSustainedAdvantageAndPersistenceMatters() {
        double resistance=CbcGcProgressionRules.resistance(1,0);
        assertEquals(.5,resistance,1e-12);
        assertTrue(CbcGcProgressionRules.resistance(1,5)>resistance);
        assertEquals(0,CbcGcProgressionRules.clearanceStep(0,1000,.4,resistance));
        assertTrue(CbcGcProgressionRules.clearanceStep(0,1000,.7,resistance)>0);
        assertEquals(0,CbcGcProgressionRules.clearanceStep(.1,30*CbcGcProgressionRules.MINUTE,.1,resistance));
    }
}
