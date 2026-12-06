package net.mcreator.cbcgc.client;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcUvSurfaceLightingTest {
    private static final Vec3 SOURCE=new Vec3(0,0,0),DOWN=new Vec3(0,-1,0),UP=new Vec3(0,1,0);
    @Test void directLightFadesWithDistanceAndEndsAtSevenBlocks() {
        float near=CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-1,0),UP);
        float far=CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-5,0),UP);
        assertTrue(near>far && far>0);
        assertTrue(CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-6,0),UP)>0);
        assertEquals(0,CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-7,0),UP));
    }
    @Test void housingHemisphereAndSurfaceOrientationRejectBackFaces() {
        assertEquals(0,CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,1,0),DOWN));
        assertEquals(0,CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-1,0),DOWN));
        assertTrue(CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-1,0),UP)>0);
    }
    @Test void sourceSingularityAndGrazingFacesDoNotProduceInvalidBrightness() {
        assertEquals(0,CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,SOURCE,UP));
        assertEquals(0,CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-1,0),new Vec3(1,0,0)));
        for(int i=1;i<700;i++) {
            float brightness=CbcGcUvSurfaceLighting.strength(SOURCE,DOWN,new Vec3(0,-i/100.0,0),UP);
            assertTrue(Float.isFinite(brightness) && brightness>=0 && brightness<=1.78F);
        }
    }
    @Test void surfacePassIsTexturedAdditiveAndDoesNotSampleOrReplaceWorldLightmap() throws Exception {
        var loader=getClass().getClassLoader();
        try(var resource=loader.getResourceAsStream("assets/cbc_gc/shaders/core/uv_surface_light.fsh")) {
            assertNotNull(resource);String shader=new String(resource.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(shader.contains("texture(Sampler0, texCoord)"));
            assertTrue(shader.contains("albedo.rgb * lightColor.rgb"));
            assertFalse(shader.contains("Sampler2"));
        }
    }
}
