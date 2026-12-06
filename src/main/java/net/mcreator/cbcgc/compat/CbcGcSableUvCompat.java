package net.mcreator.cbcgc.compat;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;

/** Nearby physical frames only; querying the lamp field never loads a plot or chunk. */
public final class CbcGcSableUvCompat {
    public static java.util.List<Vec3> frameCenters(ServerLevel level,Vec3 worldCenter,double radius) {
        var result=new java.util.ArrayList<Vec3>();result.add(worldCenter);var container=SubLevelContainer.getContainer(level);
        if(container!=null)for(var sub:container.queryIntersecting(new BoundingBox3d(new AABB(worldCenter,worldCenter).inflate(radius))))
            result.add(sub.logicalPose().transformPositionInverse(worldCenter));
        return result;
    }
    private CbcGcSableUvCompat() { }
}
