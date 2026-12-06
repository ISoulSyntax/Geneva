package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcBloodMarkPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Bounded, purely visual ground decals. No blocks, items, entities or transmission routes are created. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcBloodMarks {
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/misc/blood_stain.png");
    private static final java.util.ArrayDeque<Mark> MARKS=new java.util.ArrayDeque<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static final class Mark {
        final double x,y,z; final float angle,size; int ticks=1200;
        Mark(CbcGcBloodMarkPayload p) {
            x=p.x(); y=p.y(); z=p.z(); var random=new java.util.Random(p.seed());
            angle=random.nextFloat()*6.283185F; size=.12F+random.nextFloat()*.1F;
        }
    }
    public static void accept(CbcGcBloodMarkPayload p) {
        var level=Minecraft.getInstance().level;
        if(world!=level) { MARKS.clear(); world=level; }
        if(level==null || !Double.isFinite(p.x()) || !Double.isFinite(p.y()) || !Double.isFinite(p.z())) return;
        while(MARKS.size()>=256) MARKS.removeFirst();
        MARKS.addLast(new Mark(p));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.level!=world || mc.level==null) { MARKS.clear(); world=mc.level; return; }
        if(mc.isPaused()) return;
        MARKS.removeIf(mark->--mark.ticks<=0 || mc.level.getBlockState(BlockPos.containing(mark.x,mark.y-.02,mark.z)).isAir());
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(MARKS.isEmpty() || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || CbcGcShaderCompat.shadowPass()) return;
        var mc=Minecraft.getInstance();
        if(mc.level!=world || world==null) return;
        var pose=event.getPoseStack(); var camera=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource(); var type=RenderType.entityTranslucent(TEXTURE);
        pose.pushPose(); pose.translate(-camera.x,-camera.y,-camera.z);
        try {
            var vertices=buffers.getBuffer(type);
            for(var mark:MARKS) {
                if(camera.distanceToSqr(mark.x,mark.y,mark.z)>4096) continue;
                int light=LevelRenderer.getLightColor(world,BlockPos.containing(mark.x,mark.y,mark.z));
                float alpha=.85F*Math.min(1,mark.ticks/200F);
                float c=(float)Math.cos(mark.angle)*mark.size,s=(float)Math.sin(mark.angle)*mark.size;
                float[][] corners={{-1,-1,0,0},{-1,1,0,1},{1,1,1,1},{1,-1,1,0}};
                for(var v:corners) vertices.addVertex(pose.last().pose(),(float)(mark.x+v[0]*c-v[1]*s),(float)mark.y,
                        (float)(mark.z+v[0]*s+v[1]*c)).setColor(1,1,1,alpha).setUv(v[2],v[3])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,1,0);
            }
            buffers.endBatch(type);
        } finally { pose.popPose(); }
    }
    private CbcGcBloodMarks() { }
}
