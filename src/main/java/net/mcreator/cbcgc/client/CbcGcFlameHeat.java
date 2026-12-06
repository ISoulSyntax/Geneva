package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlameClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.joml.Vector4f;

/** Separate post chain: does not replace vanilla's or another mod's active post effect. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcFlameHeat {
    private static PostChain chain;
    private static PostPass heat;
    private static TextureTarget depth;
    private static final Vector4f[] projected=new Vector4f[8];
    private static boolean captured;
    private static float sampleTime;
    private static int width,height;
    private static boolean failed;
    private static volatile boolean reload=true;
    @EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Reload {
        @SubscribeEvent public static void register(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager->reload=true);
        }
    }
    /** Compile at the title screen too, so a bad GLSL program is visible in the launch log. */
    @SubscribeEvent public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.getOverlay()==null && CbcGcFlameTest.heatEnabled()
                && CbcGcShaderCompat.allowHeatRefraction()) prepare();
    }
    public static boolean failed() { return failed; }
    static void retry() { reload=true; }
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) { captured=false; }
    private static boolean prepare() {
        var mc=Minecraft.getInstance();
        if(reload) { dispose(); failed=false; reload=false; }
        if(failed) return false;
        try {
            var target=mc.getMainRenderTarget();
            if(chain==null) {
                chain=new PostChain(mc.getTextureManager(),mc.getResourceManager(),target,
                        ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,"shaders/post/flame_heat.json"));
                heat=chain.addPass("cbc_gc:flame_heat",target,chain.getTempTarget("swap"),false);
                chain.addPass("blit",chain.getTempTarget("swap"),target,false);
                width=0;
                org.slf4j.LoggerFactory.getLogger(CbcGcFlameHeat.class).info("Flamethrower heat refraction shader ready");
            }
            if(width!=target.width || height!=target.height || depth==null || depth.isStencilEnabled()!=target.isStencilEnabled()) {
                width=target.width; height=target.height; chain.resize(width,height);
                if(depth!=null) depth.destroyBuffers();
                depth=new TextureTarget(width,height,true,Minecraft.ON_OSX);
                if(target.isStencilEnabled()) depth.enableStencil();
            }
            return true;
        } catch(Exception exception) { fail(exception); return false; }
        finally { mc.getMainRenderTarget().bindWrite(false); }
    }
    private static void fail(Exception exception) {
        failed=true; dispose();
        org.slf4j.LoggerFactory.getLogger(CbcGcFlameHeat.class).warn("Flamethrower heat distortion disabled after shader error",exception);
    }
    /** Save world depth before Iris' final composite/hand pass can clear or replace it. */
    @SubscribeEvent public static void capture(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || !CbcGcFlameTest.heatEnabled()
                || !CbcGcShaderCompat.allowHeatRefraction()) return;
        var points=CbcGcFlameClient.heatPoints();
        if(points.isEmpty()) return;
        var target=mc.getMainRenderTarget();
        int oldDraw=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int oldRead=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport=new int[4]; org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT,viewport);
        try {
            if(!prepare()) return;
            float partial=event.getPartialTick().getGameTimeDeltaPartialTick(true);
            sampleTime=(mc.level.getGameTime()%24000+partial)/20F;
            var camera=event.getCamera().getPosition();
            int visible=0;
            for(var point:points) {
                var offset=point.subtract(camera);
                var clip=new Vector4f((float)offset.x,(float)offset.y,(float)offset.z,1);
                clip.mul(event.getModelViewMatrix()).mul(event.getProjectionMatrix());
                if(clip.w<=.05F) continue;
                float x=clip.x/clip.w*.5F+.5F, y=clip.y/clip.w*.5F+.5F;
                float radius=Math.min(.22F,.65F/clip.w);
                if(x< -radius || x>1+radius || y< -radius || y>1+radius) continue;
                projected[visible++]=new Vector4f(x,y,clip.z/clip.w*.5F+.5F,radius);
            }
            for(int i=visible;i<8;i++) projected[i]=new Vector4f(-10F,-10F,1F,0F);
            if(visible>0) {
                depth.copyDepthFrom(target);
                captured=true;
            }
        } catch(Exception exception) {
            fail(exception);
        } finally {
            // Capture occurs inside Iris' world pipeline, not necessarily on main.
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER,oldDraw);
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,oldRead);
            RenderSystem.viewport(viewport[0],viewport[1],viewport[2],viewport[3]);
        }
    }
    /** Run on the resolved main image AFTER Iris composition, BEFORE HUD/screens. */
    @SubscribeEvent public static void composite(RenderGuiEvent.Pre event) {
        var mc=Minecraft.getInstance();
        if(!captured || mc.level==null || mc.getOverlay()!=null || !CbcGcFlameTest.heatEnabled()
                || !CbcGcShaderCompat.allowHeatRefraction() || failed || chain==null || depth==null) return;
        captured=false;
        var target=mc.getMainRenderTarget();
        if(target.width!=width || target.height!=height) return;
        try {
            event.getGuiGraphics().flush();
            var shader=heat.getEffect();
            shader.setSampler("DepthSampler",depth::getDepthTextureId);
            shader.safeGetUniform("HeatTime").set(sampleTime);
            for(int i=0;i<8;i++) {
                var p=projected[i];
                shader.safeGetUniform("Heat"+i).set(p.x,p.y,p.z,p.w);
            }
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.resetTextureMatrix();
            chain.process(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        } catch(Exception exception) { fail(exception); }
        finally {
            target.bindWrite(false);
            RenderSystem.enableDepthTest(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        }
    }
    private static void dispose() {
        if(chain!=null) chain.close();
        if(depth!=null) depth.destroyBuffers();
        chain=null; heat=null; depth=null; captured=false;
    }
    private CbcGcFlameHeat() { }
}
