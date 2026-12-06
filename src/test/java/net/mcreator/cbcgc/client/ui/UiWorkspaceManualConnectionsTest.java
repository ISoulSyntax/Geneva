package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspaceManualConnectionsTest {
    @Test void disconnectedPortStaysFreeInsteadOfBeingImmediatelyCapturedAgain() {
        var graph=new UiWorkspaceConnections(new int[]{1,1});
        double[] x={0,50},y={0,0};boolean[] p={true,true};
        graph.update(x,y,p,.05);assertEquals(1,graph.activeDegree(0));
        assertTrue(graph.disconnect(0,0));
        assertEquals(0,graph.activeDegree(0));
        for(int i=0;i<100;i++)graph.update(x,y,p,.02);
        assertTrue(graph.edges().isEmpty());
    }
    @Test void occupiedSourceAnchorCanRetargetWithoutExceedingEitherCapacity() {
        var graph=new UiWorkspaceConnections(new int[]{1,1,1});
        double[] x={0,50,300},y={0,0,0};boolean[] p={true,true,true};
        graph.update(x,y,p,.05);
        x[2]=-60;
        assertEquals(UiWorkspaceConnections.EditResult.CONNECTED,graph.connect(0,0,2,-1,x,y,p));
        assertNull(graph.edgeAt(1,0));assertNotNull(graph.edgeAt(2,0));
        assertEquals(1,graph.activeDegree(0));
        for(int i=0;i<100;i++)graph.update(x,y,p,.02);
        assertEquals(0,graph.activeDegree(1));
        assertTrue(graph.degree(0)<=1 && graph.degree(2)<=1);
    }
    @Test void invalidRetargetPreservesTheExistingLink() {
        var graph=new UiWorkspaceConnections(new int[]{1,1,1,1});
        double[] x={0,40,80,120},y={0,0,0,0};boolean[] p={true,true,true,true};
        graph.update(x,y,p,.05);
        var existing=graph.edgeAt(0,0);assertNotNull(existing);
        assertEquals(UiWorkspaceConnections.EditResult.TARGET_FULL,graph.connect(0,0,2,0,x,y,p));
        assertSame(existing,graph.edgeAt(0,0));
        x[2]=500;
        assertEquals(UiWorkspaceConnections.EditResult.TOO_FAR,graph.connect(0,0,2,0,x,y,p));
        assertSame(existing,graph.edgeAt(0,0));
    }
    @Test void explicitlyReconnectingADisconnectedPairIsAllowed() {
        var graph=new UiWorkspaceConnections(new int[]{1,1});
        double[] x={0,50},y={0,0};boolean[] p={true,true};
        graph.update(x,y,p,.05);graph.disconnect(0,0);
        for(int i=0;i<100;i++)graph.update(x,y,p,.02);
        assertEquals(UiWorkspaceConnections.EditResult.CONNECTED,graph.connect(0,0,1,0,x,y,p));
        graph.update(x,y,p,.05);
        assertEquals(1,graph.activeDegree(0));assertEquals(1,graph.activeDegree(1));
    }
    @Test void componentsAndTheirColorsDistinguishGroupsAndMergeOnConnection() {
        var graph=new UiWorkspaceConnections(new int[]{2,2,2,2});
        double[] x={0,40,400,440},y={0,0,0,0};boolean[] p={true,true,true,true};
        graph.update(x,y,p,.05);
        var labels=graph.components(p);
        assertEquals(labels[0],labels[1]);assertEquals(labels[2],labels[3]);
        assertNotEquals(labels[0],labels[2]);
        assertNotEquals(UiWorkspaceConnections.componentColor(labels[0]),UiWorkspaceConnections.componentColor(labels[2]));
        x[2]=100;x[3]=140;
        int free=graph.edgeAt(1,0)==null?0:1;
        assertEquals(UiWorkspaceConnections.EditResult.CONNECTED,graph.connect(1,free,2,-1,x,y,p));
        var merged=graph.components(p);
        for(int label:merged)assertEquals(merged[0],label);
    }
    @Test void manualChoicesAndSuppressedAutomaticPairsSurviveReopening() {
        var graph=new UiWorkspaceConnections(new int[]{2,1,1});
        double[] x={0,40,300},y={0,0,0};boolean[] p={true,true,true};
        graph.update(x,y,p,.05);
        int slot=graph.edges().getFirst().slotA();
        graph.disconnect(0,slot);
        x[2]=-50;
        assertEquals(UiWorkspaceConnections.EditResult.CONNECTED,graph.connect(0,slot,2,0,x,y,p));
        var reopened=new UiWorkspaceConnections(new int[]{2,1,1});
        assertTrue(reopened.restoreState(graph.saveState()));
        for(int i=0;i<100;i++)reopened.update(x,y,p,.02);
        assertEquals(1,reopened.activeDegree(0));assertEquals(0,reopened.activeDegree(1));
        assertEquals(1,reopened.activeDegree(2));
    }
    @Test void malformedSavedStateDoesNotPartiallyOverwriteTheGraph() {
        var graph=new UiWorkspaceConnections(new int[]{1,1});
        graph.update(new double[]{0,40},new double[]{0,0},new boolean[]{true,true},.05);
        String old=graph.saveState();
        assertFalse(graph.restoreState("P 0 0\nE 0 1 0 0 1\nE 0 1 0 0 1\n"));
        assertEquals(old,graph.saveState());
        assertFalse(graph.restoreState("E 0 999 0 0 1\n"));
        assertFalse(graph.restoreState("broken"));
    }
    @Test void wireHitTestUsesTheSameCurveAsRendering() {
        assertEquals(0,UiConnectionRenderer.distance(50,10,0,0,100,0,20),1e-8);
        assertTrue(UiConnectionRenderer.distance(50,30,0,0,100,0,20)>10);
        assertEquals(0,UiConnectionRenderer.distance(0,50,0,0,0,100,20),1e-6);
    }
}
