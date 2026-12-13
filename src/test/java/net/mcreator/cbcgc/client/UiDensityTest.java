package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.*;

class UiDensityTest {
    private final ResponsiveLayoutEngine.TextMetrics text=new ResponsiveLayoutEngine.TextMetrics(60,78,54,60,120);

    @Test void themesDensitiesScalesAndAspectRatiosPreserveReachableSlots() {
        int[][] windows={{1600,1200},{1280,1024},{1920,1080},{1920,1200},{3440,1440}};
        for(var theme:CbcGcBioWorkbenchPreferences.Theme.values())
            for(var density:UiDensityMode.values())for(var window:windows)for(int scale=1;scale<=4;scale++) {
                int actual=Math.min(scale,Math.max(1,Math.min(window[0]/320,window[1]/240)));
                verify(ResponsiveLayoutEngine.calculate((window[0]+actual-1)/actual,(window[1]+actual-1)/actual,text,density));
            }
    }

    @Test void resizeSweepAndMeasuredLongLabelsDoNotOverflow() {
        for(var density:UiDensityMode.values())for(int w=320;w<=1600;w+=64)for(int h=240;h<=900;h+=60)
            verify(ResponsiveLayoutEngine.calculate(w,h,text,density));
    }

    @Test void allSectionsRemainPresentWithoutSelectorsAcrossResizeAndDensities() {
        for(var density:UiDensityMode.values())
            for(var size:new int[][]{{320,240},{640,339},{480,270},{960,540},
                    {1920,1080},{1280,1024},{320,240}}) {
                var b=ResponsiveLayoutEngine.calculate(size[0],size[1],text,density);
                assertTrue(b.rightTabs().isEmpty());
                assertTrue(b.tabs().stream().allMatch(tab->tab.width()==0));
                assertNotEquals(b.informationContent(),b.preview());
                assertEquals(b.preview(),b.expandedPreview());
                verify(b);
            }
    }

    private void verify(ResponsiveLayoutEngine.LayoutBounds b) {
        for(var r:List.of(b.panels().header(),b.panels().workspace(),b.panels().information(),
                b.panels().inventory(),b.type(),b.theme(),b.effects(),b.create(),b.clear(),b.workspaceContent())) {
            assertTrue(r.width()>0 && r.height()>0,()->"empty "+r);
            assertTrue(r.x()>=0 && r.y()>=0 && r.right()<=b.width() && r.bottom()<=b.height(),()->"outside "+r+" "+b);
        }
        assertFalse(overlap(b.panels().workspace(),b.panels().information()));
        assertFalse(overlap(b.panels().workspace(),b.panels().inventory()));
        assertEquals(18,b.slotStep());
        assertEnclosed(b.controls(),b.progress());
        var points=new ArrayList<Point>(b.playerSlots());points.addAll(b.operationSlots());points.addAll(b.chassisSlots());
        for(int i=0;i<3;i++)points.add(b.armSlot(i));
        for(int i=0;i<points.size();i++) {
            var p=points.get(i);var r=new Rect(p.x(),p.y(),16,16);
            assertTrue(p.x()>=0 && p.y()>=0 && r.right()<=b.width() && r.bottom()<=b.height(),()->"slot "+p);
            for(var control:List.of(b.type(),b.theme(),b.effects(),b.create(),b.clear()))assertFalse(overlap(r,control),()->"slot/control "+r+" "+control+" "+b);
            for(int j=0;j<i;j++)assertFalse(overlap(r,new Rect(points.get(j).x(),points.get(j).y(),16,16)),()->"slot overlap "+b);
        }
        assertTrue(b.rightTabs().isEmpty(),"No view selector may hide properties or preview");
        assertFalse(overlap(b.informationContent(),b.preview()),"Both views have independent geometry");
        assertTrue(b.informationContent().height()>=12);
        assertTrue(b.preview().height()>=12);
        assertTrue(b.preview().right()<=b.width() && b.preview().bottom()<=b.height());
        assertFalse(overlap(b.workspaceContent(),b.preview()));
        assertFalse(overlap(b.preview(),b.panels().inventory()));
        for(var p:b.chassisSlots())assertFalse(overlap(b.preview(),new Rect(p.x(),p.y(),16,16)));
    }
    @Test void autoResolvesBothAxesAndRespectsExplicitChoice() {
        assertEquals(UiDensityMode.COMFORTABLE,UiDensityResolver.resolve(UiDensityMode.AUTO,1920,1080,text).effective());
        assertEquals(UiDensityMode.COMPACT,UiDensityResolver.resolve(UiDensityMode.AUTO,1920,240,text).effective());
        assertEquals(UiDensityMode.COMPACT,UiDensityResolver.resolve(UiDensityMode.AUTO,320,1080,text).effective());
        for(var selected:UiDensityMode.values())if(selected!=UiDensityMode.AUTO)
            assertEquals(selected,UiDensityResolver.resolve(selected,320,240,text).effective());
    }
    @Test void transitionIsContinuousReversibleAndDoesNotMutateCameraOrObjectWorldPositions() {
        var a=ResponsiveLayoutEngine.calculate(640,339,text,UiDensityMode.COMFORTABLE);
        var b=ResponsiveLayoutEngine.calculate(640,339,text,UiDensityMode.COMPACT);
        var animation=new LayoutTransitionAnimator();
        animation.retarget(a,b,1000,220);
        assertSame(a,animation.at(1000));assertSame(b,animation.at(1220));
        var previous=a;
        var camera=new net.mcreator.cbcgc.client.ui.UiWorkspaceViewport();
        for(int time=1001;time<1220;time++) {
            var frame=animation.at(time);
            var projection=new net.mcreator.cbcgc.client.ui.UiWorkspaceProjection(frame.workspaceContent(),camera);
            double sx=projection.screenX(420),sy=projection.screenY(200);
            assertEquals(420,projection.worldX(sx),1e-8);assertEquals(200,projection.worldY(sy),1e-8);
            assertTrue(Math.abs(frame.workspaceContent().x()-previous.workspaceContent().x())<=2);
            assertTrue(frame.create().contains(frame.create().x()+1,frame.create().y()+1));
            previous=frame;
        }
        var current=animation.at(1100);
        animation.retarget(current,a,1100,220);
        assertSame(current,animation.at(1100));assertSame(a,animation.at(1320));
    }
    @Test void settingsPopupUsesAnimatedBoundsForClicksAndCanReverse() {
        var popup=new UiSettingsPopup();popup.setOpen(true,1000);
        var r=popup.bounds(320,240,1100);var row=popup.row(r,2);
        assertEquals(2,popup.hit(320,240,1100,row.x()+2,row.y()+2));
        double progress=popup.progress(1100);
        popup.setOpen(false,1100);assertEquals(progress,popup.progress(1100));
        assertEquals(0,popup.progress(1300));
        popup.setOpen(true,1300);assertEquals(1,popup.progress(1500));
    }
    @Test void fullHdProgressStaysInsideActionBackingAtEveryScaleAndDensity() {
        for(var density:UiDensityMode.values())for(int scale=1;scale<=4;scale++) {
            var b=ResponsiveLayoutEngine.calculate(1920/scale,1080/scale,text,density);
            assertEnclosed(b.controls(),b.progress());
            assertFalse(overlap(b.progress(),b.equipment()));
            assertFalse(overlap(b.progress(),b.create()));
            assertFalse(overlap(b.progress(),b.clear()));
        }
    }
    @Test void intermediateFramesKeepActionButtonsAndBackingPanelsSeparated() {
        for(var size:new int[][]{{640,339},{800,460},{1024,458},{1280,720}})
            for(var from:UiDensityMode.values())for(var to:UiDensityMode.values()) {
                var a=ResponsiveLayoutEngine.calculate(size[0],size[1],text,from);
                var b=ResponsiveLayoutEngine.calculate(size[0],size[1],text,to);
                for(int frame=1;frame<100;frame++) {
                    var current=LayoutTransitionAnimator.interpolate(a,b,frame/100.0);
                    assertEnclosed(current.controls(),current.progress());
                    assertFalse(overlap(current.create(),current.clear()),()->"buttons overlap "+current);
                    assertFalse(overlap(current.panels().workspace(),current.panels().information()));
                    if(!current.panels().structure().equals(current.panels().header()))
                        assertFalse(overlap(current.panels().structure(),current.panels().workspace()));
                }
            }
    }
    private static boolean overlap(Rect a,Rect b) {
        return a.x()<b.right() && a.right()>b.x() && a.y()<b.bottom() && a.bottom()>b.y();
    }
    private static void assertEnclosed(Rect outer,Rect inner) {
        assertTrue(inner.x()>=outer.x() && inner.y()>=outer.y() &&
                inner.right()<=outer.right() && inner.bottom()<=outer.bottom(),
                ()->"Progress outside action backing: "+inner+" / "+outer);
    }
}
