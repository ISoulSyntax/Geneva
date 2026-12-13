package net.mcreator.cbcgc.particle.fog;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.mcreator.cbcgc.config.CbcGcFogClientConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.bus.api.SubscribeEvent;

/** Client-only admission, reusable cloud API and disposable local test scene. Zero network sends. */
@EventBusSubscriber(modid="cbc_gc",value=Dist.CLIENT)
public final class CbcGcFogClient {
    private static final FogBudget BUDGET=new FogBudget();
    private static ClientLevel world;
    private static SpriteSet sprites;
    private static int previewTicks,clouds,frames;
    private static double px,py,pz;
    private static long lastFrame,heapStart;
    private static final long[] FRAME_TIMES=new long[16384];
    private static boolean measuring;
    private static long admitted,rejected;
    private static long clientClock;
    private CbcGcFogClient() {}
    public static void sprites(SpriteSet value) { sprites=value; }
    public static SpriteSet spriteSet() { return sprites; }
    private static void world(ClientLevel value) {
        if(world==value)return;
        world=value;BUDGET.reset();previewTicks=0;measuring=false;lastFrame=0;
        admitted=rejected=0;
        clientClock=0;
    }
    public static boolean admit(ClientLevel level,double x,double y,double z,int lifetime) {
        world(level);
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx=x-camera.x,dy=y-camera.y,dz=z-camera.z;
        var quality=CbcGcFogClientConfig.quality();
        double lod=FogAnimation.lod(Math.sqrt(dx*dx+dy*dy+dz*dz),quality);
        if(lod<=0 || level.random.nextDouble()>lod || !BUDGET.admit(clientClock,lifetime,quality)) {
            rejected++;return false;
        }
        admitted++;return true;
    }
    /** A visual emitter only. Caller controls its lifetime; no entity/world/region is registered. */
    public static void emitCloud(ClientLevel level,double x,double y,double z,float radius,int rgb,
                                  CbcGcDecorativeFogParticle.Style style,int requested) {
        if(sprites==null || !Float.isFinite(radius) || radius<=0 || style==null ||
                !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))return;
        int count=Math.clamp(requested,0,80)*CbcGcFogClientConfig.quality().layers;
        for(int i=0;i<count;i++) {
            double angle=i*2.399963229728653+clientClock*.013;
            double r=Math.sqrt((i+.5)/count)*radius;
            double sx=x+Math.cos(angle)*r,sz=z+Math.sin(angle)*r;
            double sy=y+((i*.618033988749895+clientClock*.017)%1-.5)*radius*.4;
            int life=80+level.random.nextInt(40);
            if(admit(level,sx,sy,sz,life))
                Minecraft.getInstance().particleEngine.add(new CbcGcDecorativeFogParticle(
                        level,sx,sy,sz,rgb,Math.min(2.4F,radius*.7F),sprites,life,style));
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();world(mc.level);
        if(world==null || mc.isPaused())return;
        // Server time-sync packets must not reset live visual leases.
        BUDGET.advance(++clientClock);
        if(previewTicks>0) {
            for(int i=0;i<clouds;i++) {
                double angle=i*Math.PI*2/clouds;
                emitCloud(world,px+Math.cos(angle)*5,py,pz+Math.sin(angle)*5,2.4F,0xF9F7F2,
                        CbcGcDecorativeFogParticle.Style.HAZE,3);
            }
            if(--previewTicks==0 && measuring)finish();
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { world(null); }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if(!measuring)return;
        var mc=Minecraft.getInstance();
        long now=System.nanoTime();
        if(mc.isPaused()) { lastFrame=0;return; }
        if(lastFrame!=0 && frames<FRAME_TIMES.length)FRAME_TIMES[frames++]=now-lastFrame;
        lastFrame=now;
    }
    @SubscribeEvent public static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("cbc_gc_fog")
                .then(Commands.literal("quality").then(Commands.argument("preset",StringArgumentType.word())
                        .suggests((context,builder)->{
                            for(var q:FogQuality.values())builder.suggest(q.name().toLowerCase(java.util.Locale.ROOT));
                            return builder.buildFuture();
                        }).executes(context->{
                            try {
                                if(measuring) { previewTicks=0;finish(); }
                                CbcGcFogClientConfig.quality(FogQuality.valueOf(StringArgumentType.getString(context,"preset")
                                        .toUpperCase(java.util.Locale.ROOT)));
                            } catch(IllegalArgumentException ex) {
                                context.getSource().sendFailure(Component.literal("Use low, medium, high or ultra"));return 0;
                            }
                            context.getSource().sendSuccess(()->Component.literal("Fog quality: "+CbcGcFogClientConfig.quality()),false);
                            return 1;
                        })))
                .then(Commands.literal("preview").then(Commands.argument("clouds",IntegerArgumentType.integer(0,16))
                        .executes(context->{
                            var mc=Minecraft.getInstance();
                            if(mc.player==null || mc.level==null)return 0;
                            world(mc.level);
                            px=mc.player.getX();py=mc.player.getY()+1;pz=mc.player.getZ();
                            clouds=IntegerArgumentType.getInteger(context,"clouds");previewTicks=600;
                            frames=0;lastFrame=0;heapStart=heap();measuring=true;
                            admitted=rejected=0;
                            context.getSource().sendSuccess(()->Component.literal("30-second LOCAL decorative fog preview; no server effects."),false);
                            return 1;
                        })))
                .then(Commands.literal("stop").executes(context->{
                    previewTicks=0;if(measuring)finish();return 1;
                })));
    }
    private static long heap() { var r=Runtime.getRuntime();return r.totalMemory()-r.freeMemory(); }
    private static void finish() {
        measuring=false;
        double average=0,p95=0;
        if(frames>0) {
            var sorted=java.util.Arrays.copyOf(FRAME_TIMES,frames);
            java.util.Arrays.sort(sorted);
            for(long ns:sorted)average+=ns/(double)frames/1_000_000;
            p95=sorted[(int)((frames-1)*.95)]/1_000_000D;
        }
        var mc=Minecraft.getInstance();
        String report=String.format(java.util.Locale.ROOT,
                "{\"quality\":\"%s\",\"clouds\":%d,\"frames\":%d,\"averageFrameMs\":%.3f,\"p95FrameMs\":%.3f,"
                +"\"averageFps\":%.2f,\"heapStartBytes\":%d,\"heapEndBytes\":%d,\"admitted\":%d,\"rejected\":%d,"
                +"\"activeLeases\":%d,\"sampleCapacity\":%d,\"note\":\"Frame intervals include VSync, frame caps and other mods; heap snapshots are not a leak proof.\"}%n",
                CbcGcFogClientConfig.quality(),clouds,frames,average,p95,average>0?1000/average:0,
                heapStart,heap(),admitted,rejected,BUDGET.activeLeases(),FRAME_TIMES.length);
        try {
            var folder=mc.gameDirectory.toPath().resolve("logs/fog-benchmarks");
            java.nio.file.Files.createDirectories(folder);
            var path=folder.resolve("fog-"+System.currentTimeMillis()+".json");
            java.nio.file.Files.writeString(path,report);
            if(mc.player!=null)mc.player.displayClientMessage(Component.literal("Fog report: "+path),false);
        } catch(java.io.IOException ex) {
            org.slf4j.LoggerFactory.getLogger("cbc_gc/fog").warn("Cannot save decorative fog report",ex);
        }
    }
}
