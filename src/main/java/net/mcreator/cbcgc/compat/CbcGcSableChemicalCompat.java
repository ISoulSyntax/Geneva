package net.mcreator.cbcgc.compat;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** Only loaded plot chunks near real player positions, not the remote plot-grid coordinates. */
public final class CbcGcSableChemicalCompat {
    public static LevelChunk loadedChunk(ServerLevel level,int x,int z) {
        var container=SubLevelContainer.getContainer(level);if(container==null)return null;
        var pos=new ChunkPos(x,z);if(!container.inBounds(pos))return null;
        var holder=container.getChunkHolder(pos);return holder==null?null:holder.getChunk();
    }
    public static java.util.Set<Long> plotChunks(ServerLevel level,java.util.List<ServerPlayer> players,int radius) {
        var result=new java.util.LinkedHashSet<Long>();var container=SubLevelContainer.getContainer(level);if(container==null)return result;
        for(var player:players)for(var sub:container.queryIntersecting(new BoundingBox3d(net.mcreator.cbcgc.bio.CbcGcBioSpace.bounds(player).inflate(radius*16.0+16)))) {
            for(var holder:sub.getPlot().getLoadedChunks()) {
                if(result.size()>=4096)return result;
                result.add(holder.getChunk().getPos().toLong());
            }
        }
        return result;
    }
    private CbcGcSableChemicalCompat() { }
}
