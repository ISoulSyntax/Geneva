package net.mcreator.cbcgc.client.ui;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspaceCollisionsTest {
    @Test void modulesPushApartRatherThanShareTheSamePosition() {
        double[] x={450,450},y={210,210};boolean[] present={true,true};
        UiWorkspaceCollisions.resolve(x,y,present,-1);
        assertFalse(UiWorkspaceCollisions.overlaps(x,y,present));
        assertEquals(450,(x[0]+x[1])/2,1e-6);
        assertEquals(210,(y[0]+y[1])/2,1e-6);
    }
    @Test void heldModulePushesItsNeighborWithoutBeingDisplacedInOpenSpace() {
        double[] x={450,470},y={210,210};boolean[] present={true,true};
        UiWorkspaceCollisions.resolve(x,y,present,0);
        assertEquals(450,x[0],1e-6);
        assertEquals(492,x[1],1e-6);
        assertFalse(UiWorkspaceCollisions.overlaps(x,y,present));
    }
    @Test void wallsDoNotTrapModulesOnTopOfEachOther() {
        double[] x={610,624,624},y={340,348,348};boolean[] present={true,true,true};
        UiWorkspaceCollisions.resolve(x,y,present,0);
        checkBounds(x,y);
        assertFalse(UiWorkspaceCollisions.overlaps(x,y,present));
    }
    @Test void emptySlotsDoNotPushAndDistantModulesStayPut() {
        double[] x={450,450,600},y={210,210,300};boolean[] present={true,false,true};
        var oldX=x.clone();var oldY=y.clone();
        UiWorkspaceCollisions.resolve(x,y,present,-1);
        assertArrayEquals(oldX,x);assertArrayEquals(oldY,y);
    }
    @Test void allCurrentModulesCanRecoverFromAnOldStackedSaveAndThenRest() {
        int count=net.mcreator.cbcgc.bio.CbcGcPathogenModules.MVP.size();
        for(double origin:new double[]{298,450,624}) {
            double[] x=new double[count],y=new double[count];boolean[] present=new boolean[count];
            Arrays.fill(x,origin);Arrays.fill(y,86);Arrays.fill(present,true);
            UiWorkspaceCollisions.resolve(x,y,present,0);
            checkBounds(x,y);assertFalse(UiWorkspaceCollisions.overlaps(x,y,present));
            var oldX=x.clone();var oldY=y.clone();
            for(int i=0;i<120;i++)UiWorkspaceCollisions.resolve(x,y,present,-1);
            assertArrayEquals(oldX,x,1e-5);assertArrayEquals(oldY,y,1e-5);
        }
    }
    @Test void renderedPositionsAlsoRemainSeparateDuringDragAtDifferentFrameRates() {
        for(double dt:new double[]{1.0/30,1.0/60,1.0/144,.3}) {
            double[] x={400,470,510},y={210,210,210};boolean[] present={true,true,true};
            var motion=new UiWorkspaceMotion(x,y);
            for(int frame=0;frame<100;frame++) {
                x[0]=Math.min(600,400+frame*3);
                motion.drag(0,3);
                motion.updateColliding(x,y,present,0,dt);
                double[] vx=new double[3],vy=new double[3];
                for(int i=0;i<3;i++){vx[i]=motion.item(i).x();vy[i]=motion.item(i).y();}
                assertFalse(UiWorkspaceCollisions.overlaps(vx,vy,present));
                checkBounds(vx,vy);
            }
        }
    }
    @Test void separatedLayoutSettlesWithoutContinuingToDrift() {
        double[] x={450,450,450},y={200,200,200};boolean[] present={true,true,true};
        var motion=new UiWorkspaceMotion(x,y);
        for(int i=0;i<300;i++)motion.updateColliding(x,y,present,-1,1.0/60);
        for(int i=0;i<3;i++) {
            assertEquals(x[i],motion.item(i).x(),.001);
            assertEquals(y[i],motion.item(i).y(),.001);
        }
    }
    private static void checkBounds(double[] x,double[] y) {
        for(int i=0;i<x.length;i++) {
            assertTrue(Double.isFinite(x[i]) && Double.isFinite(y[i]));
            assertTrue(x[i]>=UiWorkspaceCollisions.MIN_X-1e-6 && x[i]<=UiWorkspaceCollisions.MAX_X+1e-6);
            assertTrue(y[i]>=UiWorkspaceCollisions.MIN_Y-1e-6 && y[i]<=UiWorkspaceCollisions.MAX_Y+1e-6);
        }
    }
}
