package net.mcreator.cbcgc.client.ui;

import java.util.UUID;
import net.mcreator.cbcgc.menu.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkbenchWorkspaceTest {
    private static boolean[] installed(int... indexes) {
        boolean[] p=new boolean[WorkbenchWorkspace.COUNT];for(int i:indexes)p[i]=true;return p;
    }
    @Test void onlyLockOwnerCanMoveAndSecondViewerCannotStealIt() {
        var w=new WorkbenchWorkspace();var a=UUID.randomUUID();var b=UUID.randomUUID();
        w.tick(installed(0,1),0,id->true);
        assertTrue(w.begin(a,0,0));assertFalse(w.begin(b,0,0));
        assertFalse(w.move(b,0,500,200,1));
        assertTrue(w.move(a,0,500,200,1));assertEquals(500,w.x(0));
        w.release(a);assertTrue(w.begin(b,0,2));
    }
    @Test void expiredDisconnectedAndRemovedOwnersAreReleased() {
        var w=new WorkbenchWorkspace();var a=UUID.randomUUID();
        w.tick(installed(0),0,id->true);assertTrue(w.begin(a,0,0));
        w.tick(installed(0),61,id->true);assertNull(w.owner(0));
        assertTrue(w.begin(a,0,61));
        w.tick(installed(0),62,id->false);assertNull(w.owner(0));
        assertTrue(w.begin(a,0,62));
        w.tick(installed(),63,id->true);assertNull(w.owner(0));
    }
    @Test void invalidCoordinatesAndIndicesCannotDamageState() {
        var w=new WorkbenchWorkspace();var a=UUID.randomUUID();
        w.tick(installed(0),0,id->true);assertTrue(w.begin(a,0,0));
        int[] old=w.positions();
        assertFalse(w.move(a,0,Double.NaN,200,1));
        assertFalse(w.move(a,-1,300,200,1));
        assertArrayEquals(old,w.positions());
        assertTrue(w.move(a,0,9999,-9999,1));assertEquals(624,w.x(0));assertEquals(86,w.y(0));
    }
    @Test void occupiedModuleIsNotMovedByAnotherPlayersContactSolver() {
        var w=new WorkbenchWorkspace();var a=UUID.randomUUID();var b=UUID.randomUUID();
        w.tick(installed(0,1),0,id->true);
        assertTrue(w.begin(a,0,0));assertTrue(w.begin(b,1,0));
        double x=w.x(1),y=w.y(1);int[] before=w.positions();
        assertFalse(w.move(a,0,x,y,1));
        assertArrayEquals(before,w.positions());
    }
    @Test void serverCoordinatesGraphAndManualBreakSurviveSaveLoadButLocksDoNot() {
        var w=new WorkbenchWorkspace();var a=UUID.randomUUID();
        w.tick(installed(0,1),0,id->true);
        var edge=w.graph.edges().getFirst();
        assertTrue(w.disconnect(a,edge.a(),edge.slotA()));
        assertTrue(w.begin(a,0,1));
        var loaded=new WorkbenchWorkspace();
        assertTrue(loaded.restore(w.positions(),w.graph.saveState()));
        assertArrayEquals(w.positions(),loaded.positions());assertFalse(loaded.busy());
        for(int t=0;t<100;t++)loaded.tick(installed(0,1),t,id->true);
        assertEquals(0,loaded.graph.activeEdges().length);
    }
    @Test void viewersWithDifferentProjectionSizesCannotChangeSnapshotTopology() {
        var w=new WorkbenchWorkspace();w.tick(installed(0,1),0,id->true);
        var a=new UiWorkspaceConnections(new int[]{2,2});
        var b=new UiWorkspaceConnections(new int[]{2,2});
        // Identical topology, radically different display coordinates.
        String links="E 0 1 0 0 0\n";
        assertTrue(a.acceptSnapshot(links));assertTrue(b.acceptSnapshot(links));
        for(int frame=0;frame<100;frame++) {
            a.animate(new double[]{0,40},new double[]{0,0},.016);
            b.animate(new double[]{0,4000},new double[]{0,0},.016);
        }
        assertArrayEquals(a.activeEdges(),b.activeEdges());
        assertEquals(1,a.activeEdges().length);
    }
    @Test void corruptSavedCoordinatesAreRejectedAtomically() {
        var w=new WorkbenchWorkspace();int[] old=w.positions(),bad=old.clone();bad[0]=Integer.MAX_VALUE;
        assertFalse(w.restore(bad,""));assertArrayEquals(old,w.positions());
    }
}
