package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UiConnectionRendererTest {
    @Test void curvePassesEndpointsAndFollowsControl() {
        assertEquals(10,UiConnectionRenderer.point(10,30,50,0),1e-9);
        assertEquals(50,UiConnectionRenderer.point(10,30,50,1),1e-9);
        assertEquals(30,UiConnectionRenderer.point(10,30,50,.5),1e-9);
    }
}
