package net.mcreator.cbcgc.particle.fog;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** One ordinary particle-atlas batch, but without vanilla's alpha < .1 cutout. */
public final class CbcGcFogRenderType {
    private static ShaderInstance shader;
    public static final ParticleRenderType SOFT=new ParticleRenderType() {
        @Override public BufferBuilder begin(Tesselator tesselator,TextureManager textures) {
            var builder=ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT.begin(tesselator,textures);
            // ItemPickupParticle flushes item RenderTypes in CUSTOM before this batch.
            // Those types clear the lightmap; never inherit their sampler/color state.
            net.minecraft.client.Minecraft.getInstance().gameRenderer.lightTexture().turnOnLightLayer();
            RenderSystem.setShaderColor(1,1,1,1);
            // Fog must test scene depth but never stamp a translucent quad into it.
            RenderSystem.depthMask(false);
            // Never replace Iris's own particle program with our vanilla alpha program.
            boolean iris=net.mcreator.cbcgc.client.CbcGcShaderCompat.shaderPackActive();
            RenderSystem.setShader(()->!iris && shader!=null?shader:net.minecraft.client.renderer.GameRenderer.getParticleShader());
            return builder;
        }
        @Override public String toString() { return "CBC_GC_DECORATIVE_FOG"; }
    };
    public static ParticleRenderType particles() {
        // The standard identity is important to Iris's phased particle pipeline.
        return net.mcreator.cbcgc.client.CbcGcShaderCompat.shaderPackActive()
                ?ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT:SOFT;
    }
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath("cbc_gc","decorative_fog"),DefaultVertexFormat.PARTICLE),
                    loaded->{
                        shader=loaded;
                        org.slf4j.LoggerFactory.getLogger("cbc_gc/fog").info("Decorative fog alpha shader ready");
                    });
        } catch(java.io.IOException ex) {
            shader=null;
            org.slf4j.LoggerFactory.getLogger("cbc_gc/fog").warn("Fog shader unavailable; using vanilla particle shader",ex);
        }
    }
    private CbcGcFogRenderType() {}
}
