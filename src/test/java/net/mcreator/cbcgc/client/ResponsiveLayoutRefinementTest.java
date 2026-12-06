package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.*;

class ResponsiveLayoutRefinementTest {
    @Test void compact339ReclaimsTheStructureBandAndKeepsWorkspaceVisible() {
        var b=ResponsiveLayoutEngine.calculate(640,339);
        assertEquals(Mode.COMPACT,b.mode());
        assertSame(b.panels().header(),b.panels().structure());
        assertEquals(b.panels().header().bottom()+6,b.panels().workspace().y());
        assertTrue(b.tabs().stream().noneMatch(r->r.width()>0),"no duplicate global tabs");
        assertTrue(b.workspaceContent().height()>=150);
        assertTrue(b.workspaceContent().width()*b.workspaceContent().height()>=65000);
        assertTrue(b.workspaceContent().height()>99+48);
        for(var p:b.chassisSlots()) {
            assertTrue(b.panels().header().contains(p.x(),p.y()));
            assertTrue(b.panels().header().contains(p.x()+15,p.y()+15));
            assertFalse(overlap(new Rect(p.x(),p.y(),16,16),b.type()));
            assertFalse(overlap(new Rect(p.x(),p.y(),16,16),b.effects()));
            assertFalse(overlap(new Rect(p.x(),p.y(),16,16),b.theme()));
        }
    }

    @Test void measuredLabelsFitWithoutTruncationInCompactControlsAndLocalTabs() {
        var text=new ResponsiveLayoutEngine.TextMetrics(60,78,54,60,120);
        var b=ResponsiveLayoutEngine.calculate(640,339,text);
        assertTrue(b.rightTabs().get(0).width()-6>=text.properties());
        assertTrue(b.rightTabs().get(1).width()-6>=text.appearance());
        assertTrue(b.create().width()-6>=text.create());
        assertTrue(b.clear().width()-6>=text.clear());
        assertTrue(b.type().width()-6>=text.type());
        assertEquals(b.informationContent(),b.preview());
        assertEquals(b.informationContent(),b.expandedPreview());
        assertEquals(2,b.rightTabs().size());
        assertFalse(overlap(b.informationContent(),b.rightTabs().get(0)));
        assertFalse(overlap(b.informationContent(),b.rightTabs().get(1)));
    }

    @Test void footerUsesIndependentRegionsAndNoControlOverlapsASlot() {
        for(int w:new int[]{560,640,854,1280}) {
            var b=ResponsiveLayoutEngine.calculate(w,339);
            assertEquals(18,b.slotStep());
            assertFalse(overlap(b.inventoryItems(),b.equipment()));
            assertFalse(overlap(b.equipment(),b.controls()));
            assertEquals(b.panels().inventory().right()-6,b.controls().right());
            for(var p:b.playerSlots())assertTrue(encloses(b.inventoryItems(),p));
            for(var p:b.operationSlots())assertTrue(encloses(b.equipment(),p));
            assertTrue(b.controls().contains(b.create().x(),b.create().y()));
            assertTrue(b.controls().contains(b.clear().right()-1,b.clear().bottom()-1));
            var slots=new ArrayList<Point>(b.playerSlots());slots.addAll(b.operationSlots());
            for(var p:slots)for(var control:List.of(b.create(),b.clear(),b.progress()))
                assertFalse(overlap(new Rect(p.x(),p.y(),16,16),control));
        }
    }

    @Test void renderedControlRectanglesAreTheirHitRegionsIncludingEdges() {
        var b=ResponsiveLayoutEngine.calculate(640,339);
        var controls=new ArrayList<Rect>(b.rightTabs());
        controls.addAll(List.of(b.type(),b.theme(),b.effects(),b.create(),b.clear()));
        for(var r:controls) {
            assertTrue(r.contains(r.x(),r.y()));
            assertTrue(r.contains(r.right()-.01,r.bottom()-.01));
            assertFalse(r.contains(r.right(),r.y()));
            assertFalse(r.contains(r.x(),r.bottom()));
            assertFalse(r.contains(r.x()-.01,r.y()));
        }
    }

    @Test void scrollReachesLastLineAndRequestedPositionSurvivesResize() {
        int requested=37;
        assertEquals(88,UiInformationScroll.maxOffset(100,12));
        assertEquals(37,UiInformationScroll.clamp(requested,100,12));
        assertEquals(0,UiInformationScroll.clamp(requested,100,120));
        assertEquals(37,UiInformationScroll.clamp(requested,100,12));
        assertEquals(88,UiInformationScroll.clamp(999,100,12));
        assertEquals(0,UiInformationScroll.clamp(-2,100,12));
        assertEquals(0,UiInformationScroll.maxOffset(0,0));
    }

    @Test void squareMonitorAndResizeRetainBoundedControlsAndExplainModeChoice() {
        for(var size:new int[][]{{640,339},{1280,1024},{320,240},{640,339}}) {
            var b=ResponsiveLayoutEngine.calculate(size[0],size[1]);
            assertEquals(b,ResponsiveLayoutEngine.calculate(size[0],size[1]));
            assertFalse(b.selectionReason().isBlank());
            for(var u:b.usage())assertTrue(u.percent()>0 && u.percent()<=100);
            for(var r:List.of(b.create(),b.clear(),b.progress()))
                assertTrue(r.right()<=size[0] && r.bottom()<=size[1]);
        }
    }

    private static boolean encloses(Rect r,Point p) {
        return r.contains(p.x(),p.y()) && r.contains(p.x()+15,p.y()+15);
    }
    private static boolean overlap(Rect a,Rect b) {
        return a.x()<b.right() && a.right()>b.x() && a.y()<b.bottom() && a.bottom()>b.y();
    }
}
