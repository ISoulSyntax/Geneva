package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiDemoWorkspaceTest {
    @Test void demoConnectionsFollowPositionsAndRemainClamped() {
        var demo=new UiDemoWorkspace();
        assertFalse(demo.connected(0,2));
        assertTrue(demo.begin(2));
        demo.drag(.23,.35);
        assertTrue(demo.connected(0,2));
        demo.drag(5,-2);
        assertEquals(.92,demo.x(2),.0001);
        assertEquals(.12,demo.y(2),.0001);
        demo.release();
        demo.drag(.5,.5);
        assertEquals(.92,demo.x(2),.0001);
    }

    @Test void connectionsFadeInsteadOfJumping() {
        var demo=new UiDemoWorkspace();
        demo.begin(2);demo.drag(.23,.35);
        assertEquals(0,demo.linkOpacity(0,2));
        demo.update(.016);
        double first=demo.linkOpacity(0,2);
        assertTrue(first>0 && first<1);
        for(int i=0;i<150;i++)demo.update(.016);
        assertTrue(demo.linkOpacity(0,2)>.99);
        demo.drag(.92,.88);demo.update(.016);
        assertTrue(demo.linkOpacity(0,2)<1 && demo.linkOpacity(0,2)>0);
    }
}
