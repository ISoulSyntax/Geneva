package net.mcreator.cbcgc.client;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** AFTER_LEVEL uses an empty PoseStack. Subtract the camera once, before float conversion. */
public final class CbcGcUvSurfaceProjection {
    public static Vector3f cameraRelative(Vec3 world,Vec3 camera) {
        return new Vector3f((float)(world.x-camera.x),(float)(world.y-camera.y),(float)(world.z-camera.z));
    }
    private CbcGcUvSurfaceProjection() { }
}
