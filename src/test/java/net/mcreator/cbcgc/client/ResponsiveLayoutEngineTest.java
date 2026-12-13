package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.*;

class ResponsiveLayoutEngineTest {
    @Test void aspectRatiosAndGuiScalesUseLogicalPixelsWithoutLetterboxing() {
        int[][] windows={{1920,1080},{1920,1200},{3440,1440},{1280,1024},{1024,768},{854,480},{640,480},{1280,720}};
        for(var window:windows)for(int scale=1;scale<=4;scale++) {
            // Minecraft caps scale so the logical viewport remains at least 320x240.
            int actual=Math.min(scale,Math.max(1,Math.min(window[0]/320,window[1]/240)));
            int width=(window[0]+actual-1)/actual,height=(window[1]+actual-1)/actual;
            verify(ResponsiveLayoutEngine.calculate(width,height));
        }
    }

    private static void verify(ResponsiveLayoutEngine.LayoutBounds b) {
        var p=b.panels();
        for(var r:List.of(p.header(),p.structure(),p.workspace(),p.information(),p.inventory(),
                b.workspaceContent(),b.preview(),b.expandedPreview(),b.type(),b.create(),b.clear(),b.progress(),b.theme(),b.effects(),b.effectContent())) {
            assertTrue(r.width()>0 && r.height()>0,()->"empty "+r);
            assertTrue(r.x()>=0 && r.y()>=0 && r.right()<=b.width() && r.bottom()<=b.height(),()->"outside "+r+" "+b);
        }
        assertEquals(6,p.header().x());
        assertEquals(b.width()-6,p.header().right());
        assertEquals(b.height()-6,p.inventory().bottom());
        assertEquals(p.inventory().y()-6,p.workspace().bottom());
        if(b.mode()!=Mode.MINIMAL) {
            assertEquals(p.workspace().right()+6,p.information().x());
            assertEquals(b.width()-6,p.information().right());
        } else assertEquals(b.width()-6,p.workspace().right());
        var slots=new ArrayList<Point>(b.playerSlots());
        for(int i=0;i<3;i++)slots.add(b.armSlot(i));
        slots.addAll(b.operationSlots());
        for(int i=0;i<slots.size();i++) {
            var s=slots.get(i);
            assertTrue(s.x()>=p.inventory().x() && s.y()>=p.inventory().y()
                    && s.x()+16<=p.inventory().right() && s.y()+16<=p.inventory().bottom());
            var slot=new Rect(s.x(),s.y(),16,16);
            assertFalse(overlap(slot,b.create()));
            assertFalse(overlap(slot,b.clear()));
            for(int j=0;j<i;j++)assertFalse(overlap(slot,new Rect(slots.get(j).x(),slots.get(j).y(),16,16)));
        }
    }

    private static boolean overlap(Rect a,Rect b) {
        return a.x()<b.right() && a.right()>b.x() && a.y()<b.bottom() && a.bottom()>b.y();
    }

    @Test void extraWidthGoesToWorkspaceOnly() {
        var a=ResponsiveLayoutEngine.calculate(1280,720);
        var b=ResponsiveLayoutEngine.calculate(2560,720);
        assertEquals(a.panels().structure().width(),b.panels().structure().width());
        assertEquals(a.panels().information().width(),b.panels().information().width());
        assertEquals(1280,b.panels().workspace().width()-a.panels().workspace().width());
    }

    @Test void heightAndWidthBothSelectModes() {
        assertEquals(Mode.WIDE,ResponsiveLayoutEngine.calculate(960,540).mode());
        assertEquals(Mode.COMPACT,ResponsiveLayoutEngine.calculate(640,360).mode());
        assertEquals(Mode.COMPACT,ResponsiveLayoutEngine.calculate(1920,360).mode());
        assertEquals(Mode.MINIMAL,ResponsiveLayoutEngine.calculate(1920,240).mode());
        assertEquals(Mode.MINIMAL,ResponsiveLayoutEngine.calculate(400,1000).mode());
    }

    @Test void repeatedResizeIsDeterministicAndUsesRemainingHeight() {
        for(var size:new int[][]{{320,240},{960,540},{1720,720},{640,360},{1280,1024},{320,240}}) {
            var b=ResponsiveLayoutEngine.calculate(size[0],size[1]);
            assertEquals(b,ResponsiveLayoutEngine.calculate(size[0],size[1]));
            verify(b);
        }
        var a=ResponsiveLayoutEngine.calculate(1280,720);
        var b=ResponsiveLayoutEngine.calculate(1280,1024);
        assertEquals(304,b.panels().workspace().height()-a.panels().workspace().height());
    }

    @Test void flexHonorsLimitsAndGrowthRules() {
        var a=ResponsiveLayoutEngine.flex(2000,ResponsiveLayoutEngine.STRUCTURE,ResponsiveLayoutEngine.WORKSPACE,ResponsiveLayoutEngine.INFORMATION);
        assertEquals(260,a[0]);assertEquals(270,a[2]);assertEquals(1470,a[1]);
        var b=ResponsiveLayoutEngine.flex(750,ResponsiveLayoutEngine.STRUCTURE,ResponsiveLayoutEngine.WORKSPACE,ResponsiveLayoutEngine.INFORMATION);
        assertEquals(750,b[0]+b[1]+b[2]);
        assertTrue(b[0]>=220 && b[1]>=240 && b[2]>=190);
    }

    @Test void windowResizeSweepKeepsEveryControlInsideViewport() {
        for(int w=320;w<=2200;w+=80)for(int h=240;h<=1200;h+=60)
            verify(ResponsiveLayoutEngine.calculate(w,h));
    }
}
