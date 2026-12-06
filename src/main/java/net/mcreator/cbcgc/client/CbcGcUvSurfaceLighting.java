package net.mcreator.cbcgc.client;

import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Direct, local surface irradiance only. No lightmap, transmission or block data changes. */
public final class CbcGcUvSurfaceLighting {
    public static final double RANGE=7;
    public static float strength(Vec3 source,Vec3 outward,Vec3 point,Vec3 normal) {
        var offset=point.subtract(source);double distance=offset.length();
        if(distance<1e-5 || distance>=RANGE || offset.dot(outward)<-.01)return 0;
        double cosine=-offset.dot(normal)/distance;
        if(cosine<=.001)return 0;
        double falloff=1-distance/RANGE;
        return (float)(1.78*falloff*falloff*(.35+.65*cosine));
    }
    public static float sample(Level level,Vec3 source,Vec3 outward,Vec3 point,Vec3 normal) {
        float value=strength(source,outward,point,normal);
        if(value==0)return 0;
        // Stop just outside the receiving surface, not inside its collision shape.
        var end=point.add(normal.scale(.003));
        return level.clip(new ClipContext(source,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()))
                .getType()==HitResult.Type.MISS?value:0;
    }
    private CbcGcUvSurfaceLighting() { }
}
