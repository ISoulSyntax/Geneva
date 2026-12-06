package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcUvLampVisualsTest {
    @Test void flickerOnlyInLastMinuteAndNeverFullyBlacksOut() {
        boolean dim=false,bright=false;
        for(long t=0;t<10_000;t+=10) {
            assertEquals(1,CbcGcUvLampVisuals.brightness(60_001,t,0));
            assertEquals(0,CbcGcUvLampVisuals.brightness(0,t,0));
            float value=CbcGcUvLampVisuals.brightness(1000,t,0);
            assertTrue(value>=.6F && value<=1);dim|=value<.9F;bright|=value==1;
        }
        assertTrue(dim && bright);
    }
}
