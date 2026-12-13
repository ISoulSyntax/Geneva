package net.mcreator.cbcgc.client;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.*;

class UiSpaceUseTest {
    private final ResponsiveLayoutEngine.TextMetrics text=new ResponsiveLayoutEngine.TextMetrics(60,78,54,60,120);

    @Test void reportedScreenshotUsesLowerRightCornerForLargeLivePreview() {
        for(var density:UiDensityMode.values())for(var size:new int[][]{{473,247},{480,270},{640,339},{960,540},{1920,1080}}) {
            var b=ResponsiveLayoutEngine.calculate(size[0],size[1],text,density);
            assertEquals(size[1]-b.panels().header().x(),b.panels().information().bottom());
            assertTrue(b.preview().height()>=70,()->"Tiny preview "+b.preview()+" "+density);
            assertTrue(b.preview().width()>=100,()->"Narrow preview "+b.preview()+" "+density);
            assertEquals(b.panels().information().bottom()-UiDensityProfile.of(
                    UiDensityResolver.resolve(density,size[0],size[1],text).effective()).panelPadding(),b.preview().bottom());
            assertTrue(b.dockedAreaPercent()>90);
        }
    }

    @Test void everyDensityAspectAndScaleTilesTheBodyWithoutUnassignedCorner() {
        int[][] windows={{1920,1080},{1920,1200},{1280,1024},{1600,1200},{3440,1440}};
        for(var density:UiDensityMode.values())for(var window:windows)for(int scale=1;scale<=4;scale++) {
            int actual=Math.min(scale,Math.max(1,Math.min(window[0]/320,window[1]/240)));
            verify(ResponsiveLayoutEngine.calculate((window[0]+actual-1)/actual,(window[1]+actual-1)/actual,text,density));
        }
    }

    @Test void resizeSweepDoesNotLeaveDetachedFooterOrOverlappingTracks() {
        for(var density:UiDensityMode.values())for(int w=320;w<=2200;w+=47)for(int h=240;h<=1200;h+=71)
            verify(ResponsiveLayoutEngine.calculate(w,h,text,density));
    }

    @Test void longPropertiesCannotTakeTheReservedPreviewSpace() {
        var shortText=text.withInformationLines(3);
        var longText=text.withInformationLines(300);
        var shortLayout=ResponsiveLayoutEngine.calculate(640,339,shortText,UiDensityMode.AUTO);
        var longLayout=ResponsiveLayoutEngine.calculate(640,339,longText,UiDensityMode.AUTO);
        assertTrue(shortLayout.preview().height()>=longLayout.preview().height());
        assertTrue(longLayout.preview().height()>=100);
        assertFalse(overlap(longLayout.preview(),longLayout.informationContent()));
    }

    private void verify(ResponsiveLayoutEngine.LayoutBounds b) {
        var p=b.panels();
        var tracks=List.of(p.workspace(),p.information(),b.inventoryItems(),b.equipment(),b.controls());
        double x=p.header().right()-1,y=b.height()-p.header().x()-1;
        assertTrue(tracks.stream().anyMatch(r->r.contains(x,y)),()->"Unassigned lower-right corner "+b);
        assertEquals(p.inventory().x(),b.inventoryItems().x());
        assertEquals(p.inventory().right(),b.controls().right());
        assertTrue(b.dockedAreaPercent()>=88 && b.dockedAreaPercent()<=100,()->"Dock coverage "+b.dockedAreaPercent());
        for(int i=0;i<tracks.size();i++) {
            var r=tracks.get(i);
            assertTrue(r.width()>0 && r.height()>0);
            for(int j=0;j<i;j++)assertFalse(overlap(r,tracks.get(j)),()->"Dock overlap "+b);
        }
        for(var s:b.playerSlots())enclosed(b.inventoryItems(),new Rect(s.x(),s.y(),16,16));
        assertEquals(4,b.operationSlots().size());
        int previous=b.equipment().x();
        for(var s:b.operationSlots()) {
            var column=new Rect(s.x()-7,s.y()-14,30,44);
            enclosed(b.equipment(),column);
            assertTrue(column.x()>=previous);
            previous=column.right();
        }
        enclosed(b.controls(),b.create());enclosed(b.controls(),b.clear());enclosed(b.controls(),b.progress());
        assertFalse(overlap(b.create(),b.progress()));assertFalse(overlap(b.clear(),b.progress()));
    }
    private static void enclosed(Rect a,Rect b) {
        assertTrue(b.x()>=a.x() && b.y()>=a.y() && b.right()<=a.right() && b.bottom()<=a.bottom(),()->b+" outside "+a);
    }
    private static boolean overlap(Rect a,Rect b) {
        return a.x()<b.right() && a.right()>b.x() && a.y()<b.bottom() && a.bottom()>b.y();
    }
}
