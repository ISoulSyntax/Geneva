package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Separate biological storage. Never puts strain data into the deliberately transient chemical gas field. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcBioEnvironment extends SavedData {
    public record Cloud(Vec3 center,double radius,CbcGcBioTrace trace,java.util.UUID owner) { }
    private final java.util.Map<Long,java.util.List<CbcGcBioTrace>> water=new java.util.LinkedHashMap<>();
    private final java.util.Map<Long,java.util.UUID> owners=new java.util.HashMap<>();
    private final java.util.List<Cloud> air=new java.util.ArrayList<>();
    private int cursor;
    public static CbcGcBioEnvironment get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CbcGcBioEnvironment::new,CbcGcBioEnvironment::load),"cbc_gc_bio_environment");
    }
    public static CbcGcBioEnvironment load(CompoundTag tag,HolderLookup.Provider registries) {
        var data=new CbcGcBioEnvironment(); if(tag.getInt("Version")!=1) return data;
        var cells=tag.getList("Water",Tag.TAG_COMPOUND);
        for(int n=0;n<Math.min(65536,cells.size());n++) {
            var cell=cells.getCompound(n);var list=cell.getList("Traces",Tag.TAG_COMPOUND);
            var traces=new java.util.ArrayList<CbcGcBioTrace>();
            for(int i=0;i<Math.min(8,list.size());i++) CbcGcBioTrace.load(list.getCompound(i)).ifPresent(traces::add);
            if(!traces.isEmpty()) data.water.put(cell.getLong("Pos"),CbcGcBioTrace.merge(java.util.List.of(),traces,System.currentTimeMillis()));
            if(cell.hasUUID("Owner"))data.owners.put(cell.getLong("Pos"),cell.getUUID("Owner"));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        tag.putInt("Version",1);var cells=new ListTag();long now=System.currentTimeMillis();
        for(var entry:water.entrySet()) {
            var cell=new CompoundTag();cell.putLong("Pos",entry.getKey());var list=new ListTag();
            for(var trace:entry.getValue()) if(trace.alive(now)) list.add(trace.save());
            if(!list.isEmpty()){cell.put("Traces",list);if(owners.containsKey(entry.getKey()))cell.putUUID("Owner",owners.get(entry.getKey()));cells.add(cell);}
        }
        tag.put("Water",cells);return tag;
    }
    public int waterSize(){return water.size();}
    public int cloudCount(){return air.size();}
    public static boolean isWater(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos) && level.getFluidState(pos).is(FluidTags.WATER);}
    public int seedWater(ServerLevel level,BlockPos origin,CbcGcBioTrace source,long now) {
        int rank=source.blueprint().level("water_transmission");if(rank<1 || !isWater(level,origin)) return 0;
        var trace=new CbcGcBioTrace(source.strain(),source.config(),Math.min(source.expiresAt(),now+CbcGcBioConfig.waterMillis(rank)));
        var queue=new java.util.ArrayDeque<BlockPos>();var visited=new java.util.HashSet<Long>();queue.add(origin.immutable());int changed=0;
        while(!queue.isEmpty() && visited.size()<CbcGcBioConfig.waterFocus()) {
            var pos=queue.removeFirst();if(visited.contains(pos.asLong()) || !isWater(level,pos)) continue;
            visited.add(pos.asLong());
            if(water.containsKey(pos.asLong()) || water.size()<CbcGcBioConfig.waterCells()) {
                if(!java.util.Objects.equals(owners.get(pos.asLong()),CbcGcBioSpace.owner(level,pos))) {water.remove(pos.asLong());owners.remove(pos.asLong());}
                var previous=water.getOrDefault(pos.asLong(),java.util.List.of());var merged=CbcGcBioTrace.merge(previous,java.util.List.of(trace),now);
                if(!merged.equals(previous)){water.put(pos.asLong(),merged);var owner=CbcGcBioSpace.owner(level,pos);if(owner!=null)owners.put(pos.asLong(),owner);changed++;}
            }
            for(var direction:Direction.values()) queue.addLast(pos.relative(direction));
        }
        if(changed>0) setDirty();return changed;
    }
    public java.util.List<CbcGcBioTrace> waterAt(ServerLevel level,BlockPos pos,long now) {
        var previous=water.get(pos.asLong());if(previous==null) return java.util.List.of();
        var live=isWater(level,pos) && java.util.Objects.equals(owners.get(pos.asLong()),CbcGcBioSpace.owner(level,pos))?previous.stream().filter(t->t.alive(now)).toList():java.util.List.<CbcGcBioTrace>of();
        if(!live.equals(previous)){if(live.isEmpty()){water.remove(pos.asLong());owners.remove(pos.asLong());}else water.put(pos.asLong(),live);setDirty();}
        return live;
    }
    /** Called after the real Sable block move (assembly/split/disassembly), not a per-tick copy. */
    public void moveWater(ServerLevel destination,Iterable<BlockPos> blocks,java.util.function.Function<BlockPos,BlockPos> transform,long now) {
        var moved=new java.util.LinkedHashMap<BlockPos,java.util.List<CbcGcBioTrace>>();
        for(var source:blocks) {
            var traces=water.remove(source.asLong());owners.remove(source.asLong());
            if(traces!=null)moved.put(transform.apply(source).immutable(),traces);
        }
        if(moved.isEmpty())return;setDirty();var target=get(destination);
        for(var entry:moved.entrySet()) {
            var pos=entry.getKey();if(!isWater(destination,pos))continue;
            var previous=target.waterAt(destination,pos,now);
            if(previous.isEmpty() && target.water.size()>=CbcGcBioConfig.waterCells())continue;
            var merged=CbcGcBioTrace.merge(previous,entry.getValue(),now);if(merged.isEmpty())continue;
            target.water.put(pos.asLong(),merged);var owner=CbcGcBioSpace.owner(destination,pos);
            if(owner!=null)target.owners.put(pos.asLong(),owner);else target.owners.remove(pos.asLong());target.setDirty();
        }
    }
    public void release(ServerLevel level,Vec3 pos,CbcGcBioTrace source,long now) {
        var blueprint=source.blueprint();
        air.removeIf(c->!c.trace.alive(now));
        if(blueprint.level("air_transmission")>0 && air.size()<CbcGcBioConfig.maxAirClouds())
            air.add(new Cloud(pos,CbcGcTransmission.airRadius(blueprint.level("air_transmission")),new CbcGcBioTrace(source.strain(),source.config(),now+CbcGcBioConfig.airSeconds()*1000L),CbcGcBioSpace.owner(level,BlockPos.containing(pos))));
        if(blueprint.level("water_transmission")>0) {
            var origin=BlockPos.containing(pos);
            seedWater(level,origin,source,now);seedWater(level,origin.below(),source,now);
        }
    }
    public static boolean visible(ServerLevel level,Vec3 from,Vec3 to,LivingEntity context) {
        return level.clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,context)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }
    public void exposeAir(ServerLevel level,LivingEntity target,long tick,long now) {
        air.removeIf(c->!c.trace.alive(now) || !java.util.Objects.equals(c.owner,CbcGcBioSpace.owner(level,BlockPos.containing(c.center))));
        for(var cloud:air) if(CbcGcBioSpace.world(level,cloud.center).distanceToSqr(CbcGcBioSpace.world(level,target.getEyePosition()))<=cloud.radius*cloud.radius
                && visible(level,cloud.center,target.getEyePosition(),target))
            CbcGcTransmission.dose(target,cloud.trace,CbcGcTransmission.Route.AIR,1,true,tick,now,target.getRandom().nextDouble());
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) {
        if(!(e.getLevel() instanceof ServerLevel level) || level.getGameTime()%20!=0) return;
        var data=get(level);long now=System.currentTimeMillis();data.air.removeIf(c->!c.trace.alive(now) || !java.util.Objects.equals(c.owner,CbcGcBioSpace.owner(level,BlockPos.containing(c.center))));
        for(var cloud:data.air) if(level.hasChunkAt(BlockPos.containing(cloud.center)))
            level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(.65F,.78F,.18F),.6F),
                    cloud.center.x,cloud.center.y,cloud.center.z,5,cloud.radius*.4,.5,cloud.radius*.4,.01);
        var keys=data.water.keySet().toArray(Long[]::new);
        for(int n=0;n<Math.min(64,keys.length);n++) {
            long key=keys[(data.cursor+n)%keys.length];var pos=BlockPos.of(key);
            if(level.hasChunkAt(pos))data.waterAt(level,pos,now);
            else if(data.water.get(key).stream().noneMatch(t->t.alive(now))){data.water.remove(key);data.owners.remove(key);data.setDirty();}
        }
        data.cursor=keys.length==0?0:(data.cursor+64)%keys.length;
    }
}
