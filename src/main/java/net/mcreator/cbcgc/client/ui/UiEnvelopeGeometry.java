package net.mcreator.cbcgc.client.ui;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.cbcgc.client.ui.UiPreviewGeometry.*;

/** Decorative membranes. The same surface mapping anchors both skin and spikes. */
public final class UiEnvelopeGeometry {
    public static double scale(String outer,int layer) {
        return outer.equals("double_layer") && layer==1?1.12:1.055;
    }
    public static int layers(String outer){return outer.equals("double_layer")?2:outer.isEmpty()?0:1;}
    public static V surface(String body,String outer,V point) {
        if(outer.isEmpty())return point;
        return mapped(body,outer,layers(outer)-1,point);
    }
    private static V mapped(String body,String outer,int layer,V point) {
        double scale=scale(outer,layer);
        V direction=point.unit();
        if(outer.equals("pseudo")) {
            double fold=.014+.009*Math.sin(direction.x()*9+direction.y()*7)*
                    Math.cos(direction.z()*8-direction.y()*4);
            return point.mul(scale).add(direction.mul(fold));
        }
        if(body.equals("icosahedral") || body.equals("dodecahedral") || body.equals("dodecahedron") || body.isEmpty())
            return direction.mul(.72*scale);
        return point.mul(scale);
    }
    private static V radial(UiPreviewGeometry.V axis) {
        return axis.cross(Math.abs(axis.y())<.9?new V(0,1,0):new V(1,0,0)).unit();
    }
    public static V helicalSurface(String outer,double t,V normal) {
        if(outer.isEmpty())return UiPreviewGeometry.helixPoint(t).add(normal.mul(.095));
        V axis=UiPreviewGeometry.helixTangent(t),u=radial(axis),v=axis.cross(u);
        double angle=Math.atan2(normal.dot(v),normal.dot(u));
        return helicalPoint(outer,layers(outer)-1,t,angle);
    }
    private static V helicalPoint(String outer,int layer,double t,double angle) {
        double scale=scale(outer,layer);
        V axis=UiPreviewGeometry.helixTangent(t),u=radial(axis),v=axis.cross(u);
        double ripple=outer.equals("pseudo")?1+.065*Math.sin(t*31+angle*2)+.025*Math.cos(angle*3-t*17):1;
        V normal=u.mul(Math.cos(angle)).add(v.mul(Math.sin(angle)));
        return UiPreviewGeometry.helixPoint(t).mul(scale).add(normal.mul(.095*scale*ripple));
    }
    public static void append(List<Face> result,List<Face> capsid,String body,String outer) {
        if(outer.isEmpty())return;
        for(int layer=0;layer<layers(outer);layer++) {
            if(body.equals("helical"))helicalSkin(result,outer,layer);
            else {
                boolean polyhedron=body.equals("icosahedral") || body.startsWith("dodeca") || body.isEmpty();
                int index=0;
                for(var source:capsid) {
                    var polygon=source.vertices();
                    V center=source.center();
                    for(int i=0;i<polygon.size();i++)
                        subdivide(result,body,outer,layer,center,polygon.get(i),
                                polygon.get((i+1)%polygon.size()),polyhedron?1:0,index++);
                }
            }
        }
    }
    private static void subdivide(List<Face> result,String body,String outer,int layer,
            V a,V b,V c,int depth,int index) {
        if(depth>0) {
            V ab=a.add(b).mul(.5),bc=b.add(c).mul(.5),ca=c.add(a).mul(.5);
            subdivide(result,body,outer,layer,a,ab,ca,depth-1,index*4);
            subdivide(result,body,outer,layer,ab,b,bc,depth-1,index*4+1);
            subdivide(result,body,outer,layer,ca,bc,c,depth-1,index*4+2);
            subdivide(result,body,outer,layer,ab,bc,ca,depth-1,index*4+3);
            return;
        }
        var polygon=List.of(mapped(body,outer,layer,a),mapped(body,outer,layer,b),mapped(body,outer,layer,c));
        skinFace(result,polygon,outer,layer,index);
    }
    private static void helicalSkin(List<Face> result,String outer,int layer) {
        int sides=outer.equals("pseudo")?10:12,segments=128;
        var rings=new ArrayList<List<V>>();
        for(int i=0;i<=segments;i++) {
            var ring=new ArrayList<V>();
            for(int j=0;j<sides;j++)ring.add(helicalPoint(outer,layer,i/(double)segments,Math.PI*2*j/sides));
            rings.add(ring);
        }
        for(int i=0;i<segments;i++)for(int j=0;j<sides;j++)
            skinFace(result,List.of(rings.get(i).get(j),rings.get(i).get((j+1)%sides),
                    rings.get(i+1).get((j+1)%sides),rings.get(i+1).get(j)),outer,layer,i*sides+j);
        // Quiet end caps let the two membranes read as separate contours.
        var start=new ArrayList<>(rings.getFirst());java.util.Collections.reverse(start);
        UiPreviewGeometry.face(result,start,color(outer,layer,0),Layer.ENVELOPE);
        UiPreviewGeometry.face(result,rings.getLast(),color(outer,layer,0),Layer.ENVELOPE);
    }
    private static int color(String outer,int layer,int index) {
        return switch(outer) {
            case "lipid" -> index%11==0?0x32f4c8ae:0x26dfaa95;
            case "pseudo" -> index%5==0?0x38c6c6a9:0x25a9b5b2;
            case "double_layer" -> layer==0?0x2a88c8cd:0x2dc998bd;
            default -> 0x26cabb94;
        };
    }
    private static void skinFace(List<Face> result,List<V> vertices,String outer,int layer,int index) {
        UiPreviewGeometry.face(result,vertices,color(outer,layer,index),Layer.ENVELOPE);
        // Small inset patches suggest a membrane surface without an opaque coat,
        // heavy wireframe, or additional floating "spikes".
        if(index%(outer.equals("pseudo")?9:17)!=0)return;
        V center=new V(0,0,0);
        for(var p:vertices)center=center.add(p);
        center=center.mul(1.0/vertices.size());
        V normal=vertices.get(1).sub(vertices.get(0)).cross(vertices.get(2).sub(vertices.get(0))).unit();
        if(normal.dot(center)<0)normal=normal.mul(-1);
        var patch=new ArrayList<V>();
        double inset=outer.equals("pseudo")?.50:.27;
        for(var p:vertices)patch.add(center.add(p.sub(center).mul(inset)).add(normal.mul(.0015)));
        int tint=outer.equals("pseudo")?0x46d5c6a1:layer==0 && outer.equals("double_layer")?0x3da8ece8:0x3cf8d6c3;
        UiPreviewGeometry.face(result,patch,tint,Layer.ENVELOPE);
    }
    private UiEnvelopeGeometry(){ }
}
