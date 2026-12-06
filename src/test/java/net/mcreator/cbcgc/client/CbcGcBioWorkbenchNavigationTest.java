package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CbcGcBioWorkbenchNavigationTest {
    @Test void clampsBothEdgesOnSmallViewports() {
        assertEquals(0, CbcGcBioWorkbenchNavigation.clampOrigin(100, 320, 960));
        assertEquals(-640, CbcGcBioWorkbenchNavigation.clampOrigin(-900, 320, 960));
        assertEquals(-150, CbcGcBioWorkbenchNavigation.clampOrigin(-150, 320, 960));
    }

    @Test void centersContentWhenItFits() {
        assertEquals(160, CbcGcBioWorkbenchNavigation.clampOrigin(-100, 1280, 960));
        assertEquals(0, CbcGcBioWorkbenchNavigation.clampOrigin(100, 960, 960));
    }

    @Test void focusedSectionsStayWithinContainerEdges() {
        assertEquals(0, CbcGcBioWorkbenchNavigation.focusOrigin(100, 320, 960));
        assertEquals(-320, CbcGcBioWorkbenchNavigation.focusOrigin(480, 320, 960));
        assertEquals(-640, CbcGcBioWorkbenchNavigation.focusOrigin(900, 320, 960));
        assertEquals(160, CbcGcBioWorkbenchNavigation.focusOrigin(480, 1280, 960));
    }
}
