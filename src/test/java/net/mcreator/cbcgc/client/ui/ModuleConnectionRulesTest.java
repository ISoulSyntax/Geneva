package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.menu.ModuleConnectionRules;
import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModuleConnectionRulesTest {
    private int index(String name){return CbcGcPathogenModules.indexOf(name);}
    private boolean[] installed(String... names) {
        var result=new boolean[ModuleConnectionRules.COUNT];for(var n:names)result[index(n)]=true;return result;
    }
    private int edge(String a,String b){return ModuleConnectionRules.encode(index(a),index(b));}
    @Test void emptyWorkspaceIsRejectedButSingleModuleIsAllowed() {
        assertEquals(ModuleConnectionRules.Result.TOO_FEW,ModuleConnectionRules.validate(installed(),new int[0]));
        assertEquals(ModuleConnectionRules.Result.READY,ModuleConnectionRules.validate(installed("cough"),new int[0]));
    }
    @Test void separatePairsAreRejectedEvenWithoutIsolatedVertices() {
        var present=installed("cough","fever","fatigue","nausea");
        assertEquals(ModuleConnectionRules.Result.DISCONNECTED,ModuleConnectionRules.validate(present,
                new int[]{edge("cough","fever"),edge("fatigue","nausea")}));
    }
    @Test void connectedTreeWithinAnchorLimitsIsAccepted() {
        assertEquals(ModuleConnectionRules.Result.READY,ModuleConnectionRules.validate(
                installed("cough","fever","fatigue","nausea"),new int[]{
                        edge("cough","fever"),edge("cough","fatigue"),edge("cough","nausea")}));
    }
    @Test void isolatedVertexBreaksAnOtherwiseValidNetwork() {
        assertEquals(ModuleConnectionRules.Result.DISCONNECTED,ModuleConnectionRules.validate(
                installed("cough","fever","fatigue"),new int[]{edge("cough","fever")}));
    }
    @Test void duplicateSelfAbsentAndOutOfBoundsEdgesAreRejected() {
        var p=installed("cough","fever");int good=edge("cough","fever");
        for(var invalid:new int[][]{{good,good},{index("cough")*ModuleConnectionRules.COUNT+index("cough")},
                {edge("cough","nausea")},{-1},{ModuleConnectionRules.COUNT*ModuleConnectionRules.COUNT}})
            assertEquals(ModuleConnectionRules.Result.INVALID,ModuleConnectionRules.validate(p,invalid));
    }
    @Test void anchorLimitsAreEnforcedOnBothEndpoints() {
        assertEquals(ModuleConnectionRules.Result.INVALID,ModuleConnectionRules.validate(
                installed("bleeding","cough","fever"),new int[]{edge("bleeding","cough"),edge("bleeding","fever")}));
        assertEquals(ModuleConnectionRules.Result.READY,ModuleConnectionRules.validate(
                installed("bleeding","cough","fever"),new int[]{edge("bleeding","cough"),edge("cough","fever")}));
    }
    @Test void fadedLinesDoNotMakeADisconnectedGraphReady() {
        var graph=new UiWorkspaceConnections(CbcGcPathogenModules.MVP.stream().mapToInt(ModuleConnectionRules::capacity).toArray());
        var p=installed("cough","fever");double[] x=new double[p.length],y=new double[p.length];
        x[index("fever")]=50;graph.update(x,y,p,.05);
        assertEquals(ModuleConnectionRules.Result.READY,ModuleConnectionRules.validate(p,graph.activeEdges()));
        x[index("fever")]=200;graph.update(x,y,p,.05);
        assertFalse(graph.edges().isEmpty());
        assertEquals(ModuleConnectionRules.Result.DISCONNECTED,ModuleConnectionRules.validate(p,graph.activeEdges()));
    }
}
