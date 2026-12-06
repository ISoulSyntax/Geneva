package net.mcreator.cbcgc.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.mcreator.cbcgc.bio.CbcGcBioSpace;
import java.util.*;

/** Bounded moving sources propagated by vanilla's block light engine, including wall occlusion. */
public final class CbcGcFlameLight {
    private static ClientLevel level;
    private static volatile Map<Long,Integer> sources=Map.of();
    public static int emission(BlockGetter world,long pos) { return world==level ? sources.getOrDefault(pos,0) : 0; }
    public static void update(ClientLevel world,List<Vec3> points) {
        if(level!=world) { clear(); level=world; }
        if(world==null) return;
        Map<Long,Integer> next=new HashMap<>();
        for(Vec3 point:points) {
            if(next.size()>=32) break;
            // Each nearby Sable frame has its own plot-space light engine. Mirror the
            // world source there without loading a plot; do not bridge world and plot
            // coordinates with a huge bounding box.
            var frames=CbcGcBioSpace.physics()
                    ? net.mcreator.cbcgc.compat.CbcGcSableUvSurfaceCompat.frames(world,point)
                    : List.of(new CbcGcUvSurfaceLight.Frame(point,java.util.function.UnaryOperator.identity()));
            for(var frame:frames) {
                if(next.size()>=32)break;
                BlockPos pos=BlockPos.containing(frame.center());
                boolean loaded=CbcGcBioSpace.physics()?net.mcreator.cbcgc.compat.CbcGcSableUvSurfaceCompat.loaded(world,pos):world.hasChunkAt(pos);
                if(loaded && world.getBlockState(pos).getLightBlock(world,pos)<15)next.put(pos.asLong(),14);
            }
        }
        Map<Long,Integer> old=sources;
        sources=Map.copyOf(next);
        Set<Long> changed=new HashSet<>(old.keySet()); changed.addAll(next.keySet());
        for(long pos:changed) if(!Objects.equals(old.get(pos),next.get(pos))) world.getChunkSource().getLightEngine().checkBlock(BlockPos.of(pos));
    }
    private static void clear() {
        var old=level; var positions=sources.keySet(); sources=Map.of();
        if(old!=null) for(long pos:positions) {
            var block=BlockPos.of(pos);
            boolean loaded=CbcGcBioSpace.physics()?net.mcreator.cbcgc.compat.CbcGcSableUvSurfaceCompat.loaded(old,block):old.hasChunkAt(block);
            if(loaded)old.getChunkSource().getLightEngine().checkBlock(block);
        }
        level=null;
    }
    private CbcGcFlameLight() { }
}
