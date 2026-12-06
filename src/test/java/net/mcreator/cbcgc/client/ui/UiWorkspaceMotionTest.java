package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspaceMotionTest {
    @Test void itemsFollowAndConnectionsFade() {
        double[] x={0,50},y={0,0};
        boolean[] present={true,true};
        var motion=new UiWorkspaceMotion(x,y);
        var connections=new UiWorkspaceConnections(new int[]{1,1});
        motion.update(x,y,present,-1,.05);
        connections.update(x,y,present,.05);
        assertTrue(connections.edges().getFirst().opacity()>0);
        x[0]=20;
        motion.drag(0,5);
        motion.update(x,y,present,0,.05);
        assertTrue(motion.item(0).x()>0 && motion.item(0).x()<20);
        assertTrue(motion.lift(0)>0);
        double before=connections.edges().getFirst().opacity();
        present[1]=false;
        motion.update(x,y,present,-1,.05);
        connections.update(x,y,present,.05);
        assertTrue(connections.edges().getFirst().opacity()<before);
    }
}
