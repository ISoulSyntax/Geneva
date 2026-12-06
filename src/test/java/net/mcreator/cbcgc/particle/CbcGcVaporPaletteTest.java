package net.mcreator.cbcgc.particle;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcVaporPaletteTest {
    @Test void spritesKeepOriginalSmokeShapeAndAlpha() throws java.io.IOException {
        var loader=getClass().getClassLoader();
        var original=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(loader.getResource("assets/cbc_gc/textures/particle/vapor.png")));
        for(int i=0;i<CbcGcVaporPalette.size();i++) {
            int color=CbcGcVaporPalette.color(i);
            String path=String.format(java.util.Locale.ROOT,"assets/cbc_gc/textures/particle/vapor_%06x.png",color);
            var tinted=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(loader.getResource(path),path));
            assertEquals(original.getWidth(),tinted.getWidth());
            assertEquals(original.getHeight(),tinted.getHeight());
            for(int y=0;y<original.getHeight();y++) for(int x=0;x<original.getWidth();x++)
                assertEquals(original.getRGB(x,y)>>>24,tinted.getRGB(x,y)>>>24,"gas opacity must not change");
        }
    }
    @Test void emissiveFlameDoesNotInventSunlight() {
        for(int sky=0;sky<=15;sky++) {
            int ambient=(sky<<20) | 0x20;
            int flame=net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.emissiveBlockLight(ambient);
            assertEquals(ambient & 0xFF0000,flame & 0xFF0000);
            assertEquals(0xF0,flame & 0xFFFF);
        }
    }
    @Test void everyBakedColorSelectsItself() {
        for(int i=0;i<CbcGcVaporPalette.size();i++) assertEquals(i,CbcGcVaporPalette.nearest(CbcGcVaporPalette.color(i)));
    }
    @Test void argbAlphaDoesNotAffectSpriteSelection() {
        for(int i=0;i<CbcGcVaporPalette.size();i++) assertEquals(i,CbcGcVaporPalette.nearest(0xFF000000 | CbcGcVaporPalette.color(i)));
    }
    @Test void arbitraryColorAlwaysUsesBoundedBakedSprite() {
        for(int rgb:new int[]{0,0xFFFFFF,0x123456,0x00FF00,-1}) {
            int index=CbcGcVaporPalette.nearest(rgb);
            assertTrue(index>=0 && index<CbcGcVaporPalette.size());
        }
    }
}
