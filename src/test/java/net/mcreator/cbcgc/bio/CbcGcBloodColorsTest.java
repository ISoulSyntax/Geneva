package net.mcreator.cbcgc.bio;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcBloodColorsTest {
    @Test void creeperBloodIsBrightGreen() {
        int color=CbcGcBloodColors.color("minecraft:creeper");
        assertTrue(((color>>8)&255)>=240 && ((color>>16)&255)<100 && (color&255)<100);
    }
    @Test void endermanBloodIsDarkPurpleNotRedOrGrey() {
        int color=CbcGcBloodColors.color("minecraft:enderman");
        int r=(color>>16)&255,g=(color>>8)&255,b=color&255;
        assertTrue(b>r && r>g && b<140 && g<40);
    }
    @Test void moddedMobFallbackIsDeterministicAndNamespaceAware() {
        int first=CbcGcBloodColors.color("example:creeper");
        assertEquals(first,CbcGcBloodColors.color("example:creeper"));
        assertTrue(first>=0 && first<=0xFFFFFF);
        assertFalse(CbcGcBloodColors.hasExplicit("example:creeper"));
        assertNotEquals(CbcGcBloodColors.color("minecraft:creeper"),first);
    }
    @Test void bloodMaskIsGreyscaleVisibleAndInsideGlass() throws java.io.IOException {
        var loader=getClass().getClassLoader();
        var body=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(loader.getResource("assets/cbc_gc/textures/item/syringe.png")));
        var blood=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(loader.getResource("assets/cbc_gc/textures/item/syringe_blood.png")));
        assertEquals(32,body.getWidth()); assertEquals(body.getWidth(),blood.getWidth());
        int visible=0;
        for(int y=0;y<blood.getHeight();y++) for(int x=0;x<blood.getWidth();x++) {
            int pixel=blood.getRGB(x,y);
            if((pixel>>>24)==0) continue;
            visible++;
            assertEquals((pixel>>16)&255,(pixel>>8)&255); assertEquals((pixel>>8)&255,pixel&255);
            assertTrue((body.getRGB(x,y)>>>24)>0,"blood must not spill outside the syringe body");
        }
        assertTrue(visible>=40,"blood should be clearly visible, not a one-pixel tint");
    }
}
