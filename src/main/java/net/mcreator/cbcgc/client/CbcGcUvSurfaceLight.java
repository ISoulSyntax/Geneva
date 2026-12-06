package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcBioSpace;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.*;
import java.util.function.UnaryOperator;

/** Bounded, cached, textured receiving-surface meshes; independent of the terrain renderer. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcUvSurfaceLight {
    public static final int MAX_LAMPS=8,MAX_RAYS=4096,MAX_PATCHES=2048;
    public record Frame(Vec3 center,UnaryOperator<Vec3> world) { }
    private record Vertex(Vec3 point,float u,float v,float strength) { }
    private record Patch(Frame frame,BlockPos block,BlockState state,int color,Vertex a,Vertex b,Vertex c,Vertex d) { }
    private record Source(Vec3 center,Vec3 normal) { }
    private static final class Mesh {
        final Source source;final long tick;final List<Patch> patches=new ArrayList<>();int rays;
        Mesh(Source source,long tick) { this.source=source;this.tick=tick; }
    }
    private static final Map<CbcGcUvLampBlockEntity,Mesh> MESHES=new IdentityHashMap<>();
    private static Source source(CbcGcUvLampBlockEntity lamp) {
        var level=lamp.getLevel();var state=lamp.getBlockState();
        var local=CbcGcUvLampBlock.emitter(lamp.getBlockPos(),state);
        var center=CbcGcBioSpace.world(level,local);
        var normal=CbcGcBioSpace.world(level,local.add(Vec3.atLowerCornerOf(CbcGcUvLampBlock.outward(state).getNormal()))).subtract(center).normalize();
        return new Source(center,normal);
    }
    public static void remove(CbcGcUvLampBlockEntity lamp) { MESHES.remove(lamp); }
    public static void clear() { MESHES.clear(); }
    public static void invalidate(BlockPos pos) {
        var level=Minecraft.getInstance().level;if(level==null || MESHES.isEmpty())return;
        var world=CbcGcBioSpace.world(level,Vec3.atCenterOf(pos));
        MESHES.values().removeIf(mesh->mesh.source.center.distanceToSqr(world)<81);
    }
    private static boolean moved(Mesh mesh,Source source) {
        return mesh.source.center.distanceToSqr(source.center)>.0025 || mesh.source.normal.dot(source.normal)<.999;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();if(mc.level==null){clear();return;}if(mc.isPaused())return;
        long now=System.currentTimeMillis(),tick=mc.level.getGameTime();
        var camera=mc.gameRenderer.getMainCamera().getPosition();
        var nearby=CbcGcUvLampClient.lamps().stream().filter(lamp->CbcGcUvLampClient.running(lamp,now))
                .filter(lamp->source(lamp).center.distanceToSqr(camera)<32*32)
                .sorted(Comparator.comparingDouble(lamp->source(lamp).center.distanceToSqr(camera)))
                .limit(MAX_LAMPS).toList();
        MESHES.keySet().retainAll(nearby);
        // One rebuild per tick, oldest first. Steady lamps refresh at most twice a second.
        CbcGcUvLampBlockEntity rebuild=null;long oldest=Long.MAX_VALUE;
        for(var lamp:nearby) {
            var mesh=MESHES.get(lamp);var current=source(lamp);
            if(mesh==null){rebuild=lamp;break;}
            if((tick-mesh.tick>=10 || moved(mesh,current)) && mesh.tick<oldest){oldest=mesh.tick;rebuild=lamp;}
        }
        if(rebuild!=null)MESHES.put(rebuild,build(rebuild,tick));
    }
    private static Mesh build(CbcGcUvLampBlockEntity lamp,long tick) {
        var mc=Minecraft.getInstance();var level=mc.level;var mesh=new Mesh(source(lamp),tick);
        var frames=CbcGcBioSpace.physics()?net.mcreator.cbcgc.compat.CbcGcSableUvSurfaceCompat.frames(level,mesh.source.center)
                :List.of(new Frame(mesh.source.center,UnaryOperator.identity()));
        record Candidate(Frame frame,BlockPos pos,double distance) { }
        var candidates=new ArrayList<Candidate>();
        for(var frame:frames) {
            var center=BlockPos.containing(frame.center);
            for(var cursor:BlockPos.betweenClosed(center.offset(-8,-8,-8),center.offset(8,8,8))) {
                var pos=cursor.immutable();
                boolean loaded=CbcGcBioSpace.physics()?net.mcreator.cbcgc.compat.CbcGcSableUvSurfaceCompat.loaded(level,pos):level.hasChunkAt(pos);
                if(!loaded || pos.equals(lamp.getBlockPos()))continue;
                double distance=frame.world.apply(Vec3.atCenterOf(pos)).distanceToSqr(mesh.source.center);
                if(distance<64 && !level.getBlockState(pos).isAir())candidates.add(new Candidate(frame,pos,distance));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance));
        var random=RandomSource.create();
        for(var candidate:candidates) {
            if(mesh.rays>=MAX_RAYS || mesh.patches.size()>=MAX_PATCHES)break;
            var pos=candidate.pos;var state=level.getBlockState(pos);
            if(state.getRenderShape()!=RenderShape.MODEL)continue;
            var model=mc.getBlockRenderer().getBlockModel(state);
            var data=model.getModelData(level,pos,state,level.getModelDataManager().getAt(pos));
            var seen=Collections.newSetFromMap(new IdentityHashMap<BakedQuad,Boolean>());
            // ModelData and render layers keep modded baked models/biome tints intact.
            for(var layer:model.getRenderTypes(state,random,data))for(int side=0;side<7;side++) {
                Direction face=side==6?null:Direction.values()[side];
                if(face!=null && !Block.shouldRenderFace(state,level,pos,face,pos.relative(face)))continue;
                random.setSeed(state.getSeed(pos));
                for(var quad:model.getQuads(state,face,random,data,layer))if(seen.add(quad)) {
                    if(mesh.rays>=MAX_RAYS || mesh.patches.size()>=MAX_PATCHES)break;
                    addQuad(mesh,candidate.frame,pos,state,quad);
                }
            }
        }
        return mesh;
    }
    private static void addQuad(Mesh mesh,Frame frame,BlockPos block,BlockState state,BakedQuad quad) {
        var mc=Minecraft.getInstance();var raw=quad.getVertices();int stride=raw.length/4;
        Vec3[] p=new Vec3[4];float[] u=new float[4],v=new float[4];
        var offset=state.getOffset(mc.level,block).add(Vec3.atLowerCornerOf(block));
        for(int i=0;i<4;i++) {
            p[i]=new Vec3(Float.intBitsToFloat(raw[i*stride]),Float.intBitsToFloat(raw[i*stride+1]),Float.intBitsToFloat(raw[i*stride+2])).add(offset);
            u[i]=Float.intBitsToFloat(raw[i*stride+4]);v[i]=Float.intBitsToFloat(raw[i*stride+5]);
        }
        var normal=p[1].subtract(p[0]).cross(p[2].subtract(p[0])).normalize();
        if(normal.lengthSqr()<.5)return;
        if(normal.dot(Vec3.atLowerCornerOf(quad.getDirection().getNormal()))<0)normal=normal.scale(-1);
        var worldNormal=frame.world.apply(p[0].add(normal)).subtract(frame.world.apply(p[0])).normalize();
        var center=frame.world.apply(p[0].add(p[1]).add(p[2]).add(p[3]).scale(.25));
        if(CbcGcUvSurfaceLighting.strength(mesh.source.center,mesh.source.normal,center,worldNormal)==0)return;
        int tint=quad.isTinted()?mc.getBlockColors().getColor(state,mc.level,block,quad.getTintIndex()):0xffffff;
        var grid=new Vertex[3][3];
        for(int x=0;x<=2;x++)for(int y=0;y<=2;y++) {
            float s=x*.5F,t=y*.5F;
            var local=interpolate(p,s,t);var world=frame.world.apply(local);
            float strength=sample(mesh,world,worldNormal);
            grid[x][y]=new Vertex(local.add(normal.scale(.0005)),interpolate(u,s,t),interpolate(v,s,t),strength);
        }
        for(int x=0;x<2;x++)for(int y=0;y<2;y++) {
            if(mesh.patches.size()>=MAX_PATCHES)return;
            // A visible corner must not paint the middle of a surface through a narrow obstacle.
            if(sample(mesh,frame.world.apply(interpolate(p,(x+.5F)*.5F,(y+.5F)*.5F)),worldNormal)==0)continue;
            var a=grid[x][y];var b=grid[x+1][y];var c=grid[x+1][y+1];var d=grid[x][y+1];
            if(a.strength+b.strength+c.strength+d.strength>0)mesh.patches.add(new Patch(frame,block,state,tint,a,b,c,d));
        }
    }
    private static float sample(Mesh mesh,Vec3 point,Vec3 normal) {
        if(mesh.rays>=MAX_RAYS)return 0;mesh.rays++;
        return CbcGcUvSurfaceLighting.sample(Minecraft.getInstance().level,mesh.source.center,mesh.source.normal,point,normal);
    }
    private static Vec3 interpolate(Vec3[] points,float s,float t) {
        return points[0].lerp(points[1],s).lerp(points[3].lerp(points[2],s),t);
    }
    private static float interpolate(float[] values,float s,float t) {
        return (values[0]*(1-s)+values[1]*s)*(1-t)+(values[3]*(1-s)+values[2]*s)*t;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || MESHES.isEmpty()
                || CbcGcShaderCompat.shadowPass() || !CbcGcUvSurfaceRenderType.ready())return;
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        long now=System.currentTimeMillis();var camera=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();var type=CbcGcUvSurfaceRenderType.LIGHT;
        // AFTER_LEVEL supplies an empty PoseStack. Use the event's actual world view/projection,
        // not implicit RenderSystem matrices (which shader pipelines may have already changed).
        CbcGcUvSurfaceRenderType.worldMatrices(event.getModelViewMatrix(),event.getProjectionMatrix());
        var consumer=buffers.getBuffer(type);
        for(var entry:MESHES.entrySet()) {
            var lamp=entry.getKey();var mesh=entry.getValue();
            if(!CbcGcUvLampClient.running(lamp,now) || moved(mesh,source(lamp)))continue;
            float flicker=CbcGcUvLampVisuals.brightness(lamp.remainingMillis(now),now,lamp.getBlockPos().asLong());
            for(var patch:mesh.patches) {
                if(mc.level.getBlockState(patch.block)!=patch.state)continue;
                for(int i=0;i<4;i++) {
                    var vertex=switch(i){case 0->patch.a;case 1->patch.b;case 2->patch.c;default->patch.d;};
                    var point=patch.frame.world.apply(vertex.point);
                    var relative=CbcGcUvSurfaceProjection.cameraRelative(point,camera);
                    consumer.addVertex(relative.x,relative.y,relative.z)
                            .setUv(vertex.u,vertex.v).setColor((patch.color>>16&255)/255F*.065F,
                                    (patch.color>>8&255)/255F*.34F,(patch.color&255)/255F,
                                    Math.min(1,vertex.strength*flicker));
                }
            }
        }
        buffers.endBatch(type);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if(event.getLevel().isClientSide())clear(); }
    private CbcGcUvSurfaceLight() { }
}
