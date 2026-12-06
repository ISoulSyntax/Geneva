package net.mcreator.cbcgc.compat;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.mcreator.cbcgc.client.CbcGcUvSurfaceLight.Frame;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.function.UnaryOperator;

/** Optional client physical frames; never queries entities or constructs a world-to-plot AABB. */
public final class CbcGcSableUvSurfaceCompat {
    public static List<Frame> frames(ClientLevel level,Vec3 source) {
        var result=new ArrayList<Frame>();result.add(new Frame(source,UnaryOperator.identity()));
        var container=SubLevelContainer.getContainer(level);
        if(container!=null)for(var sub:container.queryIntersecting(new BoundingBox3d(new AABB(source,source).inflate(8)))) {
            if(result.size()>=8)break;
            result.add(new Frame(sub.logicalPose().transformPositionInverse(source),point->sub.logicalPose().transformPosition(point)));
        }
        return result;
    }
    public static boolean loaded(ClientLevel level,BlockPos pos) {
        var container=SubLevelContainer.getContainer(level);var chunk=new ChunkPos(pos);
        if(container!=null && container.inBounds(chunk)) {
            var holder=container.getChunkHolder(chunk);return holder!=null && holder.getChunk()!=null;
        }
        return level.hasChunkAt(pos);
    }
    private CbcGcSableUvSurfaceCompat() { }
}
