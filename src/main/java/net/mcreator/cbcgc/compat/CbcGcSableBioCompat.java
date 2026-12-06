package net.mcreator.cbcgc.compat;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Transform positions, never transplant an entity just to measure its distance. */
public final class CbcGcSableBioCompat {
    public static Vec3 world(Level level,Vec3 point){return SableCompanion.INSTANCE.projectOutOfSubLevel(level,point);}
    public static Vec3 hitWorld(Level level,BlockHitResult hit) {
        var location=hit.getLocation();
        if(hit.getType()!=HitResult.Type.BLOCK || location.distanceToSqr(Vec3.atCenterOf(hit.getBlockPos()))>4)return world(level,location);
        // A collision often lies exactly on the plot block boundary; resolve the
        // frame from the hit block's interior, not the ambiguous boundary point.
        var owner=SableCompanion.INSTANCE.getContaining(level,Vec3.atCenterOf(hit.getBlockPos()));
        return owner==null?location:owner.logicalPose().transformPosition(location);
    }
    public static java.util.UUID owner(ServerLevel level,BlockPos pos) {
        var sub=SableCompanion.INSTANCE.getContaining(level,pos);return sub==null?null:sub.getUniqueId();
    }
    public static Vec3 anchor(Entity entity,Vec3 point) {
        var api=SableCompanion.INSTANCE;
        if(api.getContaining(entity.level(),point)!=null)return point;
        var owner=api.getTrackingOrVehicleSubLevel(entity);
        return owner==null?point:owner.logicalPose().transformPositionInverse(point);
    }
    private static Vec3[] corners(Entity entity) {
        var b=entity.getBoundingBox();var owner=SableCompanion.INSTANCE.getContaining(entity);
        var points=new Vec3[8];
        for(int i=0;i<8;i++) {
            var p=new Vec3((i&1)==0?b.minX:b.maxX,(i&2)==0?b.minY:b.maxY,(i&4)==0?b.minZ:b.maxZ);
            points[i]=owner==null?p:owner.logicalPose().transformPosition(p);
        }
        return points;
    }
    public static AABB bounds(Entity entity) {
        var points=corners(entity);double x=Double.POSITIVE_INFINITY,y=x,z=x,X=Double.NEGATIVE_INFINITY,Y=X,Z=X;
        for(var p:points){x=Math.min(x,p.x);y=Math.min(y,p.y);z=Math.min(z,p.z);X=Math.max(X,p.x);Y=Math.max(Y,p.y);Z=Math.max(Z,p.z);}
        return new AABB(x,y,z,X,Y,Z);
    }
    /** SAT on transformed entity boxes: rotated enclosing AABBs must not cause false contact. */
    public static boolean contact(Entity a,Entity b) {
        var left=corners(a);var right=corners(b);var axes=new java.util.ArrayList<Vec3>();
        Vec3[] u={left[1].subtract(left[0]),left[2].subtract(left[0]),left[4].subtract(left[0])};
        Vec3[] v={right[1].subtract(right[0]),right[2].subtract(right[0]),right[4].subtract(right[0])};
        java.util.Collections.addAll(axes,u);java.util.Collections.addAll(axes,v);
        for(var p:u)for(var q:v)axes.add(p.cross(q));
        for(var axis:axes) {
            if(axis.lengthSqr()<1e-20)continue;
            double minA=Double.POSITIVE_INFINITY,maxA=Double.NEGATIVE_INFINITY,minB=minA,maxB=maxA;
            for(var p:left){double n=p.dot(axis);minA=Math.min(minA,n);maxA=Math.max(maxA,n);}
            for(var p:right){double n=p.dot(axis);minB=Math.min(minB,n);maxB=Math.max(maxB,n);}
            if(maxA<=minB+1e-9 || maxB<=minA+1e-9)return false;
        }
        return true;
    }
    public static Vec3 inFrame(Level level,Vec3 point,BlockPos frame) {
        var owner=SableCompanion.INSTANCE.getContaining(level,frame);var global=world(level,point);
        return owner==null?global:owner.logicalPose().transformPositionInverse(global);
    }
    public static java.util.List<BlockPos> waterPositions(Level level,Vec3 point) {
        var positions=new java.util.LinkedHashSet<BlockPos>();var api=SableCompanion.INSTANCE;
        Vec3 global=world(level,point);positions.add(BlockPos.containing(global));
        api.<Object,SubLevelAccess>runIncludingSubLevels(level,global,true,null,(sub,pos)->{positions.add(pos.immutable());return null;});
        // Explicitly include the original storage coordinate, even before the broad-phase bounds refresh.
        positions.add(BlockPos.containing(point));return java.util.List.copyOf(positions);
    }
    private CbcGcSableBioCompat() { }
}
