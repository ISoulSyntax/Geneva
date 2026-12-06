package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrganInertiaTest {
    @Test void inputContinuesAfterPhysicalMouseStopsWithoutInventingDistance() {
        var inertia=new UiOrganInertia();double first=inertia.step(100,.01,.25);
        assertTrue(first>0 && first<100);double tail=inertia.step(0,.01,.25);assertTrue(tail>0);
        double sum=first+tail;for(int i=0;i<1000;i++)sum+=inertia.step(0,.01,.25);
        assertEquals(100,sum,1e-6);assertEquals(0,inertia.pending());
    }
    @Test void reservoirSettlesAtSameRateAcrossFrameRates() {
        for(double dt:new double[]{1.0/30,1.0/60,1.0/144}) {
            var inertia=new UiOrganInertia();double sum=inertia.step(100,dt,.45);
            for(int i=1;i<Math.round(1/dt);i++)sum+=inertia.step(0,dt,.45);
            assertEquals(100*(1-Math.exp(-3/.45)),sum,1e-5);
        }
    }
    @Test void resetAndHealthyModeNeverReplayOldMovement() {
        var inertia=new UiOrganInertia();inertia.step(100,.01,.45);inertia.reset();
        assertEquals(0,inertia.step(0,.01,.45));assertEquals(15,inertia.step(15,.01,0));
        assertEquals(0,inertia.pending());
    }
}
