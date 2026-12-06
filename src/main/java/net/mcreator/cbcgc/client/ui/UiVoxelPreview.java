package net.mcreator.cbcgc.client.ui;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.Comparator;

/** Sorted, two-sided translucent preview, isolated from world depth and item rendering. */
public final class UiVoxelPreview extends RenderType {
    private static final RenderType PREVIEW=create("cbc_gc_model_preview",DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,262144,false,false,CompositeState.builder()
                    .setShaderState(RENDERTYPE_GUI_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL)
                    .createCompositeState(false));
    public static void draw(GuiGraphics g,String genome,String body,String outer,String details) {
        g.flush();
        VertexConsumer buffer=g.bufferSource().getBuffer(PREVIEW);
        Matrix4f matrix=g.pose().last().pose();
        var faces=new ArrayList<DrawFace>();
        boolean faceted=body.equals("icosahedral") || body.equals("dodecahedral") || body.equals("dodecahedron");
        double normalScale=Math.max(1e-8,Math.sqrt(matrix.m02()*matrix.m02()+matrix.m12()*matrix.m12()+matrix.m22()*matrix.m22()));
        for(var face:UiPreviewGeometry.mesh(genome,body,outer,details).faces())
            faces.add(new DrawFace(face,depth(face.center(),matrix),
                    UiPreviewSurfaceStyle.color(face,
                            faceted || face.layer()==UiPreviewGeometry.Layer.ENVELOPE?depth(face.normal(),matrix)/normalScale:0,faceted)));
        // Back shell -> internal genome -> front shell, preserving alpha on all faces.
        faces.sort(Comparator.comparingDouble(DrawFace::depth));
        for(var entry:faces) {
            var face=entry.face();
            var polygon=face.vertices();
            for(int i=1;i<polygon.size()-1;i++) {
                vertex(buffer,matrix,polygon.get(0),entry.color());
                vertex(buffer,matrix,polygon.get(i),entry.color());
                vertex(buffer,matrix,polygon.get(i+1),entry.color());
                vertex(buffer,matrix,polygon.get(i+1),entry.color());
            }
        }
        g.flush();
    }
    private record DrawFace(UiPreviewGeometry.Face face,double depth,int color) { }
    private static double depth(UiPreviewGeometry.V v,Matrix4f m){return m.m02()*v.x()+m.m12()*v.y()+m.m22()*v.z()+m.m32();}
    private static void vertex(VertexConsumer buffer,Matrix4f m,UiPreviewGeometry.V v,int color) {
        buffer.addVertex(m,(float)v.x(),(float)v.y(),(float)v.z()).setColor(color);
    }
    private UiVoxelPreview(){super("unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
}
