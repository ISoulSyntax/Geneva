package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcJournalLayoutTest {
    @Test void sheetScaleIsValidated() {
        var min=new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(0,500,500,0,false,450);
        var max=new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(0,500,500,0,false,1200);
        assertTrue(min.valid());
        assertTrue(max.valid());
        assertFalse(new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(0,500,500,0,false,449).valid());
        assertFalse(new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(0,500,500,0,false,1201).valid());
    }
    @Test void layoutFitsDifferentGuiSizesWithoutUpscaling() {
        for(var size:new int[][]{{320,240},{373,341},{1920,1080},{640,360}}) {
            float scale=CbcGcJournalLayout.scaleFor(size[0],size[1],344,344);
            assertTrue(344*scale<=size[0]+.001 && 344*scale<=size[1]+.001);
            assertTrue(scale>0 && scale<=1);
        }
    }
    @Test void abbreviatedIdsAreExplicitGroups() {
        assertEquals("0123 4567 89AB…",CbcGcJournalLayout.compact(UUID.fromString("01234567-89ab-cdef-0123-456789abcdef")));
    }
    @Test void inlineInputCoordinatesFollowPaperRotationAndScale() {
        for(double scale:new double[]{.45,.7,1,1.2})
            for(double angle:new double[]{-22,-10,0,15,22})
                for(double[] local:new double[][]{{8,24},{60,28},{111,33},{0,0},{120,132}}) {
                    double a=Math.toRadians(angle),dx=(local[0]-60)*scale,dy=(local[1]-66)*scale;
                    double x=143+60*scale+dx*Math.cos(a)-dy*Math.sin(a);
                    double y=37+66*scale+dx*Math.sin(a)+dy*Math.cos(a);
                    var result=CbcGcJournalLayout.toSheet(x,y,143,37,scale,angle,120,132);
                    assertEquals(local[0],result.x(),1e-8);
                    assertEquals(local[1],result.y(),1e-8);
                }
    }
}
