package net.mcreator.cbcgc.bio;

import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import java.util.*;

/** Loaded charged lamps only, a once-per-second spatial index, and bounded nearby-chunk depot discovery. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcUvLight {
    public static final double RANGE=6,AIR_MULTIPLIER=.5;
    public static final long CYCLE_MILLIS=30_000;
    private record Cell(int x,int y,int z) {
        static Cell at(Vec3 p) { return new Cell((int)Math.floor(p.x/8),(int)Math.floor(p.y/8),(int)Math.floor(p.z/8)); }
    }
    private record Emitter(CbcGcUvLampBlockEntity lamp,Vec3 center,Vec3 normal) { }
    private static final class Progress {
        ItemStack reference,snapshot;long start,lastTick;
        Progress(ItemStack item,long tick,long now) { reference=item;snapshot=item.copy();start=now;lastTick=tick; }
    }
    private static final class Field {
        final Set<CbcGcUvLampBlockEntity> lamps=Collections.newSetFromMap(new IdentityHashMap<>());
        final Map<Cell,List<Emitter>> cells=new HashMap<>();
        final Map<DepotBlockEntity,Progress> progress=new IdentityHashMap<>();
        final List<Emitter> emitters=new ArrayList<>();
        long bucket=Long.MIN_VALUE,lastProcess=Long.MIN_VALUE;
    }
    private static final Map<ServerLevel,Field> FIELDS=new IdentityHashMap<>();
    public static void register(CbcGcUvLampBlockEntity lamp) {
        if(lamp.getLevel() instanceof ServerLevel level) {
            var field=FIELDS.computeIfAbsent(level,k->new Field());if(field.lamps.add(lamp)){field.bucket=Long.MIN_VALUE;field.lastProcess=Long.MIN_VALUE;}
        }
    }
    public static void unregister(CbcGcUvLampBlockEntity lamp) {
        if(lamp.getLevel() instanceof ServerLevel level) {
            var field=FIELDS.get(level);if(field!=null && field.lamps.remove(lamp))field.bucket=Long.MIN_VALUE;
        }
    }
    private static LevelChunk loadedChunk(ServerLevel level,int x,int z) {
        if(CbcGcBioSpace.physics()) {
            var plot=net.mcreator.cbcgc.compat.CbcGcSableChemicalCompat.loadedChunk(level,x,z);if(plot!=null)return plot;
        }
        return level.getChunkSource().getChunkNow(x,z);
    }
    private static Field snapshot(ServerLevel level,long tick,long now) {
        var field=FIELDS.get(level);if(field==null)return null;
        if(field.bucket==tick/20)return field;
        field.bucket=tick/20;field.cells.clear();field.emitters.clear();
        field.lamps.removeIf(lamp->lamp.isRemoved() || lamp.getLevel()!=level || !lamp.active(now));
        for(var lamp:field.lamps) {
            var pos=lamp.getBlockPos();var chunk=loadedChunk(level,pos.getX()>>4,pos.getZ()>>4);
            if(chunk==null || chunk.getBlockEntities().get(pos)!=lamp)continue;
            var local=CbcGcUvLampBlock.emitter(pos,lamp.getBlockState());var center=CbcGcBioSpace.world(level,local);
            var normal=CbcGcBioSpace.world(level,local.add(Vec3.atLowerCornerOf(CbcGcUvLampBlock.outward(lamp.getBlockState()).getNormal()))).subtract(center).normalize();
            var emitter=new Emitter(lamp,center,normal);field.emitters.add(emitter);field.cells.computeIfAbsent(Cell.at(center),k->new ArrayList<>()).add(emitter);
        }
        return field;
    }
    public static boolean illuminated(ServerLevel level,Vec3 localPoint,long tick,long now) {
        var field=snapshot(level,tick,now);if(field==null || field.emitters.isEmpty())return false;
        var point=CbcGcBioSpace.world(level,localPoint);var cell=Cell.at(point);
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)for(var emitter:field.cells.getOrDefault(new Cell(cell.x+x,cell.y+y,cell.z+z),List.of())) {
            if(!emitter.lamp.active(now))continue;
            var offset=point.subtract(emitter.center);
            if(offset.lengthSqr()>RANGE*RANGE || offset.dot(emitter.normal)<-1e-7)continue;
            if(level.clip(new ClipContext(emitter.center,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()==HitResult.Type.MISS)return true;
        }
        return false;
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void checkSpawn(MobSpawnEvent.PositionCheck event) {
        if(!(event.getLevel() instanceof ServerLevel level) || !FIELDS.containsKey(level))return;
        // Check the spawn space above the floor, not the supporting block or ambient light.
        switch(event.getSpawnType()) {
            case NATURAL, CHUNK_GENERATION, SPAWNER, TRIAL_SPAWNER, PATROL, REINFORCEMENT -> {
                if(illuminated(level,event.getEntity().position().add(0,.5,0),level.getGameTime(),System.currentTimeMillis()))
                    event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
            default -> { } // Explicit placement, breeding and conversions are not ambient spawns.
        }
    }
    public static double airMultiplier(net.minecraft.world.entity.LivingEntity target,long tick,long now) {
        return target.level() instanceof ServerLevel level && illuminated(level,target.getEyePosition(),tick,now)?AIR_MULTIPLIER:1;
    }
    public static void process(ServerLevel level,long tick,long now) {
        var field=snapshot(level,tick,now);if(field==null || field.lastProcess==tick)return;field.lastProcess=tick;
        var chunks=new LinkedHashSet<Long>();
        for(var emitter:field.emitters) {
            var frames=CbcGcBioSpace.physics()?net.mcreator.cbcgc.compat.CbcGcSableUvCompat.frameCenters(level,emitter.center,RANGE):new ArrayList<>(List.of(emitter.center));
            frames.add(Vec3.atCenterOf(emitter.lamp.getBlockPos()));
            for(var center:frames) {
                int minX=(int)Math.floor((center.x-RANGE)/16),maxX=(int)Math.floor((center.x+RANGE)/16);
                int minZ=(int)Math.floor((center.z-RANGE)/16),maxZ=(int)Math.floor((center.z+RANGE)/16);
                for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)chunks.add(net.minecraft.world.level.ChunkPos.asLong(x,z));
            }
        }
        var lit=Collections.newSetFromMap(new IdentityHashMap<DepotBlockEntity,Boolean>());
        for(long key:chunks) {
            var pos=new net.minecraft.world.level.ChunkPos(key);var chunk=loadedChunk(level,pos.x,pos.z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof DepotBlockEntity depot && !depot.isRemoved()) {
                var item=depot.getHeldItem();if(item.isEmpty())continue;
                var sample=Vec3.atBottomCenterOf(depot.getBlockPos()).add(0,1.05,0);
                if(!illuminated(level,sample,tick,now))continue;
                lit.add(depot);var progress=field.progress.get(depot);
                if(progress==null || progress.reference!=item || !ItemStack.matches(progress.snapshot,item) || tick-progress.lastTick!=20 || now<progress.start) {
                    progress=new Progress(item,tick,now);field.progress.put(depot,progress);
                }
                progress.lastTick=tick;
                if(now-progress.start>=CYCLE_MILLIS) {
                    CbcGcUvDisinfection.treat(item,now,level.random::nextDouble);
                    progress.snapshot=item.copy();progress.start=now;
                    // Preserve Create's transported-item state, angle and processing locks; only components changed.
                    depot.setChanged();depot.sendData();
                }
            }
        }
        field.progress.keySet().retainAll(lit);
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if(event.getLevel() instanceof ServerLevel level && level.getGameTime()%20==0)process(level,level.getGameTime(),System.currentTimeMillis());
    }
    @SubscribeEvent public static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if(event.getLevel() instanceof ServerLevel level)FIELDS.remove(level);
    }
    private CbcGcUvLight() { }
}
