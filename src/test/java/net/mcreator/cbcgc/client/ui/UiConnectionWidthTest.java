package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiConnectionWidthTest {
    @Test void thicknessKeepsTheSameProportionToModuleSizeAtEveryZoom() {
        for(double scale:new double[]{.125,.25,.5,1,2,4})
            assertEquals(2.0/32,UiConnectionRenderer.strokeWidth(scale)/(32*scale),1e-10);
    }
    @Test void zoomingOutAllowsSubpixelThicknessInsteadOfClampingToGuiPixels() {
        assertEquals(.5,UiConnectionRenderer.strokeWidth(.25),1e-10);
        assertEquals(0,UiConnectionRenderer.strokeWidth(0));
        assertEquals(0,UiConnectionRenderer.strokeWidth(Double.NaN));
    }
}
