package net.mcreator.cbcgc.client;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcUvSurfaceProjectionTest {
    @Test void subtractsCameraExactlyOnceAndPreservesFarWorldSubBlockPrecision() {
        var vertex=CbcGcUvSurfaceProjection.cameraRelative(new Vec3(20_000_000.125,65,20_000_002.25),new Vec3(20_000_000,64,20_000_000));
        assertEquals(.125F,vertex.x);assertEquals(1,vertex.y);assertEquals(2.25F,vertex.z);
    }
    @Test void movingCameraChangesRelativePositionButNeverTheWorldAnchor() {
        var world=new Vec3(3,2,7);
        for(var camera:new Vec3[]{new Vec3(0,0,0),new Vec3(1,2,3),new Vec3(-12,6,10)}) {
            var relative=CbcGcUvSurfaceProjection.cameraRelative(world,camera);
            assertEquals(world.x,relative.x+camera.x,1e-6);assertEquals(world.y,relative.y+camera.y,1e-6);assertEquals(world.z,relative.z+camera.z,1e-6);
        }
    }
    @Test void explicitViewRotationAlignsSurfaceWithTerrainInsteadOfTheScreen() {
        var camera=new Vec3(10,64,10);var world=new Vec3(12,65,7);
        var relative=CbcGcUvSurfaceProjection.cameraRelative(world,camera);
        var view=new Matrix4f().rotateY(.7F).rotateX(-.3F);
        var projected=view.transform(new Vector4f(relative,1));
        var expected=new Matrix4f(view).translate(-10,-64,-10).transform(new Vector4f(12,65,7,1));
        assertEquals(expected.x,projected.x,1e-5);assertEquals(expected.y,projected.y,1e-5);assertEquals(expected.z,projected.z,1e-5);
        assertTrue(Math.abs(projected.x-relative.x)>0.1,"empty AFTER_LEVEL pose must not discard camera rotation");
    }
    @Test void shaderUsesDedicatedExplicitWorldMatricesNotImplicitRenderSystemUniforms() throws Exception {
        var loader=getClass().getClassLoader();
        try(var resource=loader.getResourceAsStream("assets/cbc_gc/shaders/core/uv_surface_light.vsh")) {
            assertNotNull(resource);String shader=new String(resource.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(shader.contains("UvProjectionMat * UvViewMat * vec4(Position, 1.0)"));
            assertFalse(shader.contains("uniform mat4 ModelViewMat"));assertFalse(shader.contains("uniform mat4 ProjMat"));
        }
    }
}
