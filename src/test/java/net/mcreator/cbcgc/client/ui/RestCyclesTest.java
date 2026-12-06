package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.bio.CbcGcRestCycles;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RestCyclesTest {
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    @Test void initialRestStartsAfterGlobalStagesAndEndsAtExactOnlineBoundary() {
        long start=35*MINUTE;
        assertFalse(CbcGcRestCycles.resting(start-1,start,2*HOUR,0));
        assertTrue(CbcGcRestCycles.resting(start,start,2*HOUR,0));
        assertTrue(CbcGcRestCycles.resting(start+2*HOUR-1,start,2*HOUR,0));
        assertFalse(CbcGcRestCycles.resting(start+2*HOUR,start,2*HOUR,0));
        assertEquals(0,CbcGcRestCycles.activeBefore(start+2*HOUR,start,2*HOUR,0));
        assertEquals(MINUTE,CbcGcRestCycles.activeBefore(start+2*HOUR+MINUTE,start,2*HOUR,0));
    }
    @Test void cyclesBeginActiveAndHaveEqualWindows() {
        for(long phase:new long[]{30,40,50,60,90}) {
            long p=phase*MINUTE;
            assertFalse(CbcGcRestCycles.resting(0,0,0,p));
            assertFalse(CbcGcRestCycles.resting(p-1,0,0,p));
            assertTrue(CbcGcRestCycles.resting(p,0,0,p));
            assertTrue(CbcGcRestCycles.resting(2*p-1,0,0,p));
            assertFalse(CbcGcRestCycles.resting(2*p,0,0,p));
            assertEquals(2*p,CbcGcRestCycles.activeBefore(3*p,0,0,p));
            assertEquals(2*p,CbcGcRestCycles.activeBefore(4*p,0,0,p));
        }
    }
    @Test void combinedModulesHaveInitialRestOnlyOnce() {
        long p=30*MINUTE;
        assertTrue(CbcGcRestCycles.resting(HOUR,0,2*HOUR,p));
        assertFalse(CbcGcRestCycles.resting(2*HOUR,0,2*HOUR,p));
        assertTrue(CbcGcRestCycles.resting(2*HOUR+p,0,2*HOUR,p));
        assertFalse(CbcGcRestCycles.resting(2*HOUR+2*p,0,2*HOUR,p));
        assertEquals(3*p,CbcGcRestCycles.activeBefore(2*HOUR+5*p,0,2*HOUR,p));
    }
    @Test void boundaryOverlapCountsOnlyActualActivePortionWithoutRoundingLoss() {
        long p=30*MINUTE;
        assertEquals(500,CbcGcRestCycles.activeBetween(p-500,p+500,0,0,p));
        assertEquals(500,CbcGcRestCycles.restBetween(p-500,p+500,0,0,p));
        assertEquals(500,CbcGcRestCycles.activeBetween(2*p-500,2*p+500,0,0,p));
        assertEquals(0,CbcGcRestCycles.activeBetween(p+1000,2*p,0,0,p));
    }
    @Test void splitStepsMatchOneIntervalAndLargeOnlineAgesDoNotOverflow() {
        long p=30*MINUTE,origin=5*MINUTE,initial=2*HOUR;
        long end=origin+initial+7*p+123;
        long expected=CbcGcRestCycles.activeBetween(0,end,origin,initial,p),sum=0;
        for(long from=0;from<end;from+=997)sum+=CbcGcRestCycles.activeBetween(from,Math.min(end,from+997),origin,initial,p);
        assertEquals(expected,sum);
        long total=CbcGcRestCycles.activeBefore(Long.MAX_VALUE,origin,initial,p);
        assertTrue(total>0 && total<Long.MAX_VALUE);
        assertEquals(0,CbcGcRestCycles.activeBetween(end,end,origin,initial,p));
    }
    @Test void missingModulesLeaveExistingOnlineProgressUnchanged() {
        assertFalse(CbcGcRestCycles.resting(100*HOUR,30*MINUTE,0,0));
        assertEquals(100*HOUR-30*MINUTE,CbcGcRestCycles.activeBefore(100*HOUR,30*MINUTE,0,0));
        assertEquals(0,CbcGcRestCycles.restBetween(0,100*HOUR,30*MINUTE,0,0));
    }
    @Test void immuneWorkIsHalfInRestAndUnchangedOutsideIt() {
        assertEquals(1000,CbcGcRestCycles.immuneWork(1000,0));
        assertEquals(500,CbcGcRestCycles.immuneWork(1000,1000));
        assertEquals(750,CbcGcRestCycles.immuneWork(1000,500));
    }
}
