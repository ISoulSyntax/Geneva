package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiModelCameraTest {
    @Test void cameraClampsAndResets() {
        var camera=new UiModelCamera();
        camera.rotate(100,1000);
        assertEquals(55,camera.pitch());
        camera.zoom(100);assertEquals(1.5f,camera.zoom());
        camera.zoom(.001);assertEquals(.6f,camera.zoom());
        camera.reset();assertEquals(0,camera.yaw());assertEquals(0,camera.pitch());assertEquals(1,camera.zoom());
    }
}
