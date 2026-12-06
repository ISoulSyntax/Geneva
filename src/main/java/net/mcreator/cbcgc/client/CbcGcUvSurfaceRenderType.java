package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import java.io.IOException;
import org.joml.Matrix4f;

/** Additive albedo-textured pass: blue illumination, not opaque blue paint or an aura plane. */
public final class CbcGcUvSurfaceRenderType extends RenderType {
    private static ShaderInstance shader;
    public static final RenderType LIGHT=create("cbc_gc_uv_surface_light",DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,262144,false,false,CompositeState.builder()
                    .setShaderState(new ShaderStateShard(()->shader))
                    .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS,false,true))
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                    .setLayeringState(POLYGON_OFFSET_LAYERING).setCullState(NO_CULL)
                    .createCompositeState(false));
    private CbcGcUvSurfaceRenderType() { super("unused",DefaultVertexFormat.POSITION_TEX_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{}); }
    public static boolean ready() { return shader!=null; }
    public static void worldMatrices(Matrix4f view,Matrix4f projection) {
        // Custom names prevent BufferUploader from replacing these with RenderSystem defaults.
        java.util.Objects.requireNonNull(shader.getUniform("UvViewMat")).set(view);
        java.util.Objects.requireNonNull(shader.getUniform("UvProjectionMat")).set(projection);
    }
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),ResourceLocation.fromNamespaceAndPath("cbc_gc","uv_surface_light"),
                    DefaultVertexFormat.POSITION_TEX_COLOR),loaded->{shader=loaded;CbcGcUvSurfaceLight.clear();});
        } catch(IOException exception) { throw new java.io.UncheckedIOException("Cannot load UV surface light shader",exception); }
    }
}
