package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspaceViewportTest {
    @Test void zoomKeepsWorldPointUnderCursor() {
        var camera=new UiWorkspaceViewport();
        double x=camera.worldX(.23),y=camera.worldY(.72);
        camera.zoomAt(.23,.72,1.4);
        assertEquals(x,camera.worldX(.23),1e-9);
        assertEquals(y,camera.worldY(.72),1e-9);
        camera.pan(.1,-.2);
        assertEquals(.23,camera.screenX(camera.worldX(.23)),1e-9);
        camera.reset();assertEquals(1,camera.zoom());
    }

    @Test void clampsExtremeZoom() {
        var camera=new UiWorkspaceViewport();
        camera.zoomAt(.5,.5,100);
        assertEquals(2.5,camera.zoom());
        camera.zoomAt(.5,.5,.001);
        assertEquals(.65,camera.zoom());
    }
}
