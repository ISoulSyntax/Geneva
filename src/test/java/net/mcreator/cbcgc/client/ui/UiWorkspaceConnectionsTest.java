package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.bio.CbcGcSymptomModules;
import net.mcreator.cbcgc.client.ResponsiveLayoutEngine;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspaceConnectionsTest {
    @Test void capacitiesFollowExistingSeverityAndCategoryNotModuleLevel() {
        for(var module:CbcGcPathogenModules.MVP) {
            var symptom=CbcGcSymptomModules.find(module.id());
            int expected=module.category()==CbcGcPathogenModules.Category.TRANSMISSION?2:
                    symptom==null?2:switch(symptom.severity()){case LIGHT->3;case MEDIUM->2;case HEAVY->1;};
            assertEquals(expected,UiWorkspaceConnections.capacity(module),module.id());
        }
    }
    @Test void eachConnectionConsumesAnAnchorAtBothEndsAndCannotExceedLimits() {
        var graph=new UiWorkspaceConnections(new int[]{3,1,1,1,1,2});
        graph.update(new double[]{0,40,0,-40,0,200},new double[]{0,0,40,0,-40,200},
                new boolean[]{true,true,true,true,true,true},.05);
        assertEquals(3,graph.degree(0));
        for(int i=0;i<6;i++)assertTrue(graph.degree(i)<=graph.capacity(i));
        for(var e:graph.edges()) {
            assertNotEquals(e.a(),e.b());
            assertTrue(e.slotA()<graph.capacity(e.a()));assertTrue(e.slotB()<graph.capacity(e.b()));
        }
    }
    @Test void closeCandidatesArePrioritizedAndEstablishedEdgesDoNotChurn() {
        var graph=new UiWorkspaceConnections(new int[]{1,1,1});
        double[] x={0,50,80},y={0,0,0};boolean[] present={true,true,true};
        graph.update(x,y,present,.05);
        assertEquals(1,graph.edges().getFirst().a());assertEquals(2,graph.edges().getFirst().b());
        var edge=graph.edges().getFirst();
        x[0]=49;
        for(int i=0;i<50;i++)graph.update(x,y,present,.02);
        assertSame(edge,graph.edges().getFirst());
    }
    @Test void releaseHysteresisAndFadeDoNotPermitDuplicateOrExtraLinks() {
        var graph=new UiWorkspaceConnections(new int[]{1,1,1});
        double[] x={0,50,400},y={0,0,0};boolean[] present={true,true,true};
        for(int i=0;i<60;i++)graph.update(x,y,present,1.0/60);
        var edge=graph.edges().getFirst();
        x[1]=115;graph.update(x,y,present,.05);assertTrue(edge.active());
        x[1]=150;x[2]=30;graph.update(x,y,present,.05);
        assertFalse(edge.active());assertEquals(1,graph.degree(0));
        assertEquals(0,graph.degree(2),"Fading connection still owns its anchor");
        for(int i=0;i<100;i++)graph.update(x,y,present,.02);
        assertEquals(1,graph.degree(0));assertEquals(1,graph.degree(2));assertEquals(0,graph.degree(1));
    }
    @Test void removedModulesReleaseTheirTargetsAndFreeAnchors() {
        var graph=new UiWorkspaceConnections(new int[]{2,1});
        boolean[] present={true,true};
        graph.update(new double[]{0,40},new double[]{0,0},present,.05);
        present[1]=false;
        for(int i=0;i<100;i++)graph.update(new double[]{0,40},new double[]{0,0},present,.02);
        assertTrue(graph.edges().isEmpty());
    }
    @Test void equalVisibleDistanceConnectsOnBothAxesAtGuiScaleTwoFourAndZoom() {
        for(int scale:new int[]{2,4})for(double zoom:new double[]{.8,1,2})
            for(boolean vertical:new boolean[]{false,true}) {
                var camera=new UiWorkspaceViewport();camera.zoomAt(.5,.5,zoom);camera.pan(.2,-.1);
                var p=new UiWorkspaceProjection(ResponsiveLayoutEngine.calculate(1920/scale,1080/scale).workspaceContent(),camera);
                double[] wx={430,430+(vertical?0:p.worldDeltaX(80*camera.zoom()))};
                double[] wy={200,200+(vertical?p.worldDeltaY(80*camera.zoom()):0)};
                var graph=new UiWorkspaceConnections(new int[]{1,1});
                double[] x={p.screenX(wx[0])/camera.zoom(),p.screenX(wx[1])/camera.zoom()};
                double[] y={p.screenY(wy[0])/camera.zoom(),p.screenY(wy[1])/camera.zoom()};
                graph.update(x,y,new boolean[]{true,true},.05);
                assertEquals(1,graph.edges().size(),"Vertical and horizontal connection range must match");
            }
    }
    @Test void movingTargetKeepsTheSameAnchorWhileItsAngleSmoothlyTracks() {
        var graph=new UiWorkspaceConnections(new int[]{1,1});
        boolean[] present={true,true};
        for(int i=0;i<200;i++)graph.update(new double[]{0,60},new double[]{0,0},present,.02);
        var edge=graph.edges().getFirst();var anchor=graph.anchor(0,edge.slotA());
        double previous=anchor.angle();
        graph.update(new double[]{0,0},new double[]{0,60},present,1.0/60);
        assertSame(edge,graph.edges().getFirst());
        assertTrue(anchor.angle()>previous && anchor.angle()<Math.PI/2);
        for(int i=0;i<200;i++)graph.update(new double[]{0,0},new double[]{0,60},present,.02);
        assertEquals(Math.PI/2,anchor.angle(),1e-6);
    }
}
