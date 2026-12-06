package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcBioWorkbenchLayoutTest {
    @Test void selectsResponsiveModes() {
        assertEquals(CbcGcBioWorkbenchLayout.Mode.WIDE,CbcGcBioWorkbenchLayout.calculate(960,540).mode());
        assertEquals(CbcGcBioWorkbenchLayout.Mode.COMPACT,CbcGcBioWorkbenchLayout.calculate(640,360).mode());
        assertEquals(CbcGcBioWorkbenchLayout.Mode.MINIMAL,CbcGcBioWorkbenchLayout.calculate(320,240).mode());
    }

    @Test void regionsStayInLogicalViewport() {
        for(var viewport:new int[][]{{320,240},{427,240},{640,360},{683,384},{960,540},
                {1280,720},{1720,720},{1920,1080}}) {
            var layout=CbcGcBioWorkbenchLayout.calculate(viewport[0],viewport[1]);
            for(var r:new CbcGcBioWorkbenchLayout.Rect[]{layout.header(),layout.structure(),
                    layout.workspace(),layout.information(),layout.inventory()}) {
                assertTrue(r.width()>0 && r.height()>0);
                assertTrue(r.x()>=0 && r.y()>=0 && r.right()<=viewport[0] && r.bottom()<=viewport[1]);
            }
            assertTrue(layout.workspace().bottom()<=layout.inventory().y());
        }
    }

    @Test void realSlotGeometryFitsAndDoesNotOverlap() {
        for(var viewport:new int[][]{{320,240},{427,240},{640,360},{960,540},{1920,1080}}) {
            var layout=CbcGcBioWorkbenchLayout.calculate(viewport[0],viewport[1]);
            var positions=new java.util.ArrayList<CbcGcBioWorkbenchLayout.Point>();
            for(int i=0;i<36;i++)positions.add(CbcGcBioWorkbenchLayout.playerSlot(layout,i));
            for(int i=0;i<7;i++)positions.add(CbcGcBioWorkbenchLayout.operationSlot(layout,i));
            var bounds=layout.inventory();
            for(int i=0;i<positions.size();i++) {
                var p=positions.get(i);
                assertTrue(p.x()>=bounds.x() && p.y()>=bounds.y()
                        && p.x()+16<=bounds.right() && p.y()+16<=bounds.bottom());
                for(int j=0;j<i;j++) {
                    var q=positions.get(j);
                    assertTrue(Math.abs(p.x()-q.x())>=16 || Math.abs(p.y()-q.y())>=16);
                }
            }
            for(int i=0;i<4;i++) {
                var p=CbcGcBioWorkbenchLayout.chassisSlot(layout,i);
                var r=layout.structure();
                assertTrue(p.x()>=r.x() && p.y()>=r.y()
                        && p.x()+16<=r.right() && p.y()+16<=r.bottom());
            }
        }
    }
}
