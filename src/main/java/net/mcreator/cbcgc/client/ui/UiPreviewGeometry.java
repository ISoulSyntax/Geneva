package net.mcreator.cbcgc.client.ui;

import java.util.*;

/** Pure, decorative geometry. No item rules, biological calculations or world state. */
public final class UiPreviewGeometry {
    public enum Layer { CAPSID, GENOME, ENVELOPE, SPIKE }
    public record V(double x,double y,double z) {
        V add(V v){return new V(x+v.x,y+v.y,z+v.z);}
        V sub(V v){return new V(x-v.x,y-v.y,z-v.z);}
        V mul(double n){return new V(x*n,y*n,z*n);}
        double dot(V v){return x*v.x+y*v.y+z*v.z;}
        V cross(V v){return new V(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}
        double length(){return Math.sqrt(dot(this));}
        V unit(){return mul(1/Math.max(1e-12,length()));}
    }
    public record Face(List<V> vertices,int color,Layer layer) {
        public Face { vertices=List.copyOf(vertices); }
        public V center(){
            double x=0,y=0,z=0;
            for(var v:vertices){x+=v.x;y+=v.y;z+=v.z;}
            return new V(x/vertices.size(),y/vertices.size(),z/vertices.size());
        }
        public V normal(){return vertices.get(1).sub(vertices.get(0)).cross(vertices.get(2).sub(vertices.get(0))).unit();}
    }
    public record Attachment(V surface,V root,V normal,String style) { }
    public record Mesh(List<Face> faces,UiPreviewFit.Extents extents,List<Attachment> attachments) {
        public Mesh(List<Face> faces){this(faces,measure(faces),List.of());}
        public Mesh(List<Face> faces,List<Attachment> attachments){this(faces,measure(faces),attachments);}
        public Mesh { faces=List.copyOf(faces);attachments=List.copyOf(attachments); }
        private static UiPreviewFit.Extents measure(List<Face> faces) {
            double x=0,y=0,z=0;
            for(var face:faces)for(var v:face.vertices()) {
                x=Math.max(x,Math.abs(v.x));y=Math.max(y,Math.abs(v.y));z=Math.max(z,Math.abs(v.z));
            }
            return new UiPreviewFit.Extents(Math.max(.01,x),Math.max(.01,y),Math.max(.01,z));
        }
    }
    private record Key(String genome,String body,String outer,String details) { }
    private static final Map<Key,Mesh> CACHE=new LinkedHashMap<>(32,.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key,Mesh> entry){return size()>32;}
    };
    public static synchronized Mesh mesh(String genome,String body,String outer,String details) {
        return CACHE.computeIfAbsent(new Key(genome,body,outer,details),UiPreviewGeometry::build);
    }
    private static final V LIGHT=new V(-.4,-.7,1).unit();
    private static final List<List<V>> ICOSAHEDRON=platonic(false);
    private static final List<List<V>> DODECAHEDRON=platonic(true);

    public static V helixPoint(double t) {
        double a=t*Math.PI*7;
        return new V(.50*Math.cos(a),-.55+1.10*t,.50*Math.sin(a));
    }
    public static V helixTangent(double t) {
        double a=t*Math.PI*7;
        return new V(-.50*Math.PI*7*Math.sin(a),1.10,.50*Math.PI*7*Math.cos(a)).unit();
    }
    private static Mesh build(Key key) {
        var capsid=new ArrayList<Face>();
        var attachments=new ArrayList<Attachment>();
        int shell=0x70b8c6df;
        switch(key.body) {
            case "helical" -> {
                var path=new ArrayList<V>();
                for(int i=0;i<=128;i++) {
                    path.add(helixPoint(i/128.0));
                }
                tube(capsid,path,.095,8,shell,Layer.CAPSID);
            }
            case "bullet" -> lathe(capsid,new double[][]{{-.53,.34},{-.40,.36},{.14,.36},
                    {.30,.32},{.42,.22},{.49,.11},{.51,0}},16,shell,false);
            case "conical" -> lathe(capsid,new double[][]{{-.62,.53},{-.51,.53},{.61,.05},{.65,0}},16,shell,false);
            case "brick" -> {
                var vertices=new ArrayList<V>();
                for(int x:new int[]{-1,1})for(int y:new int[]{-1,1})for(int z:new int[]{-1,1}) {
                    vertices.add(new V(x*.65,y*.40,z*.48));
                    vertices.add(new V(x*.75,y*.30,z*.48));
                    vertices.add(new V(x*.75,y*.40,z*.38));
                }
                for(var polygon:hull(vertices))face(capsid,polygon,shell,Layer.CAPSID);
            }
            case "pleomorphic" -> lathe(capsid,new double[][]{{-.64,0},{-.55,.37},{-.32,.58},
                    {0,.66},{.28,.59},{.49,.41},{.60,0}},18,shell,true);
            case "dodecahedral", "dodecahedron" -> {
                for(var polygon:DODECAHEDRON)face(capsid,polygon,shell,Layer.CAPSID);
            }
            default -> {
                for(var polygon:ICOSAHEDRON)face(capsid,polygon,shell,Layer.CAPSID);
            }
        }
        var result=new ArrayList<Face>();
        if(!key.body.isEmpty())result.addAll(capsid);
        if(!key.genome.isEmpty())genome(result,key.genome,key.body);
        UiEnvelopeGeometry.append(result,capsid,key.body,key.outer);
        if(!key.details.isEmpty()) {
            int color=switch(key.details){case "enzymatic" -> 0xffb98be8;case "double_lock" -> 0xffeacb81;
                case "glycan" -> 0xffa9dcbd;default -> 0xffe5e8ef;};
            if(key.body.equals("helical")) {
                for(int i=0;i<12;i++) {
                    // Same centerline and phase as the shell, not arbitrary rows
                    // around an imaginary cylinder between the real turns.
                    double t=(i+1)/13.0,a=t*Math.PI*7;
                    V normal=new V(Math.cos(a),0,Math.sin(a));
                    V surface=UiEnvelopeGeometry.helicalSurface(key.outer,t,normal);
                    V root=surface.sub(normal.mul(.012));
                    attachments.add(new Attachment(surface,root,normal,key.details));
                    spike(result,root,normal,color,key.details);
                }
            } else {
                // Attach to real face centers, not six floating AABB corners.
                for(int i=0;i<Math.min(12,capsid.size());i++) {
                    var f=capsid.get(i*capsid.size()/Math.min(12,capsid.size()));
                    V normal=f.normal();
                    if(normal.dot(f.center())<0)normal=normal.mul(-1);
                    V surface=UiEnvelopeGeometry.surface(key.body,key.outer,f.center());
                    if(!key.outer.isEmpty() && (key.body.equals("icosahedral") || key.body.startsWith("dodeca")))
                        normal=surface.unit();
                    V root=surface.sub(normal.mul(.012));
                    attachments.add(new Attachment(surface,root,normal,key.details));
                    spike(result,root,normal,color,key.details);
                }
            }
        }
        return new Mesh(result,attachments);
    }
    private static void genome(List<Face> faces,String genome,String body) {
        if(body.equals("helical")){helicalGenome(faces,genome);return;}
        int color=genome.contains("dna")?0xffffca65:0xff69e5e9;
        boolean paired=genome.startsWith("ds"),retro=genome.equals("ssrna_rt");
        int strands=paired || retro?2:1;
        double halfHeight=body.equals("brick")?.23:body.equals("conical")?.30:body.equals("bullet")?.28:.40;
        double radius=body.equals("conical")?.10:body.equals("bullet")?.12:.16;
        double turns=switch(genome){case "dsrna" -> 3.2;case "ssdna" -> 1.4;case "ssrna_minus" -> 2.8;
            case "ssrna_rt" -> 1.7;default -> 2.5;};
        for(int strand=0;strand<strands;strand++) {
            var path=new ArrayList<V>();
            for(int i=0;i<=64;i++) {
                double t=i/64.0,a=t*Math.PI*2*turns+strand*Math.PI;
                double r=paired?radius:radius*(.68+.25*Math.sin(t*Math.PI*6));
                path.add(new V(r*Math.cos(a),-halfHeight+2*halfHeight*t,r*Math.sin(a)));
            }
            tube(faces,path,genome.contains("dna")?.023:.018,6,color,Layer.GENOME);
        }
        if(paired)for(int i=0;i<=15;i++) {
            double t=i/15.0,a=t*Math.PI*2*turns;
            V v=new V(radius*Math.cos(a),-halfHeight+2*halfHeight*t,radius*Math.sin(a));
            tube(faces,List.of(v,new V(-v.x,v.y,-v.z)),.012,4,0xffe9e7ad,Layer.GENOME);
        }
    }
    private static void helicalGenome(List<Face> faces,String genome) {
        boolean paired=genome.startsWith("ds"),retro=genome.equals("ssrna_rt");
        int strands=paired || retro?2:1,color=genome.contains("dna")?0xffffca65:0xff69e5e9;
        double twists=genome.equals("dsrna")?12:genome.equals("ssdna")?5:genome.equals("ssrna_minus")?9:7;
        for(int strand=0;strand<strands;strand++) {
            var path=new ArrayList<V>();
            for(int i=0;i<=128;i++) {
                double t=.025+.95*i/128.0,phase=t*Math.PI*2*twists+strand*Math.PI;
                V center=helixPoint(t),tangent=helixTangent(t),u=perpendicular(tangent),v=tangent.cross(u);
                double radius=paired || retro?.022:genome.equals("ssdna")?.017:.010+.006*Math.sin(t*Math.PI*12);
                path.add(center.add(u.mul(radius*Math.cos(phase))).add(v.mul(radius*Math.sin(phase))));
            }
            tube(faces,path,paired?.010:retro?.012:.017,6,color,Layer.GENOME);
        }
        if(paired)for(int i=0;i<32;i++) {
            double t=.04+.92*i/31.0,phase=t*Math.PI*2*twists;
            V center=helixPoint(t),axis=helixTangent(t),u=perpendicular(axis),v=axis.cross(u);
            V delta=u.mul(.022*Math.cos(phase)).add(v.mul(.022*Math.sin(phase)));
            tube(faces,List.of(center.add(delta),center.sub(delta)),.005,4,0xffe9e7ad,Layer.GENOME);
        }
    }
    private static void spike(List<Face> faces,V base,V normal,int color,String style) {
        V axis=normal.unit(),u=perpendicular(axis),v=axis.cross(u);
        if(style.equals("glycan")) {
            V fork=base.add(axis.mul(.065));
            tube(faces,List.of(base,fork),.014,5,color,Layer.SPIKE);
            for(int side:new int[]{-1,1}) {
                V tip=base.add(axis.mul(.12)).add(u.mul(side*.042));
                tube(faces,List.of(fork,tip),.011,5,color,Layer.SPIKE);
                knob(faces,tip,u,v,axis,.021,color);
            }
        } else if(style.equals("double_lock")) {
            V fork=base.add(axis.mul(.05));
            tube(faces,List.of(base,fork),.022,6,color,Layer.SPIKE);
            for(int side:new int[]{-1,1}) {
                V elbow=fork.add(u.mul(side*.027)),tip=elbow.add(axis.mul(.065));
                tube(faces,List.of(fork,elbow,tip),.016,6,color,Layer.SPIKE);
                knob(faces,tip,u,v,axis,.023,color);
            }
        } else {
            V neck=base.add(axis.mul(style.equals("enzymatic")?.082:.095));
            tube(faces,List.of(base,neck),.020,6,color,Layer.SPIKE);
            if(style.equals("enzymatic"))for(int i=0;i<3;i++) {
                double a=i*Math.PI*2/3;
                knob(faces,neck.add(u.mul(.023*Math.cos(a))).add(v.mul(.023*Math.sin(a))),
                        u,v,axis,.026,color);
            } else knob(faces,neck,u,v,axis,.038,color);
        }
    }
    private static void knob(List<Face> faces,V center,V u,V v,V axis,double radius,int color) {
        V top=center.add(axis.mul(radius)),bottom=center.sub(axis.mul(radius));
        for(int i=0;i<6;i++) {
            V a=ring(center,u,v,radius,i,6),b=ring(center,u,v,radius,i+1,6);
            face(faces,List.of(a,b,top),color,Layer.SPIKE);
            face(faces,List.of(b,a,bottom),color,Layer.SPIKE);
        }
    }
    private static V perpendicular(V n){return n.cross(Math.abs(n.y)<.9?new V(0,1,0):new V(1,0,0)).unit();}
    private static V ring(V center,V u,V v,double radius,int i,int count) {
        double a=2*Math.PI*i/count;
        return center.add(u.mul(radius*Math.cos(a))).add(v.mul(radius*Math.sin(a)));
    }
    private static void tube(List<Face> faces,List<V> path,double radius,int sides,int color,Layer layer) {
        var rings=new ArrayList<List<V>>();
        for(int i=0;i<path.size();i++) {
            V tangent=path.get(Math.min(path.size()-1,i+1)).sub(path.get(Math.max(0,i-1))).unit();
            V u=perpendicular(tangent),v=tangent.cross(u);
            var vertices=new ArrayList<V>();
            for(int j=0;j<sides;j++)vertices.add(ring(path.get(i),u,v,radius,j,sides));
            rings.add(vertices);
        }
        for(int i=0;i<rings.size()-1;i++)for(int j=0;j<sides;j++)
            face(faces,List.of(rings.get(i).get(j),rings.get(i).get((j+1)%sides),
                    rings.get(i+1).get((j+1)%sides),rings.get(i+1).get(j)),color,layer);
        face(faces,reversed(rings.getFirst()),color,layer);
        face(faces,rings.getLast(),color,layer);
    }
    private static void lathe(List<Face> faces,double[][] profile,int sides,int color,boolean irregular) {
        var rings=new ArrayList<List<V>>();
        for(var row:profile) {
            var ring=new ArrayList<V>();
            for(int i=0;i<sides;i++) {
                double a=2*Math.PI*i/sides;
                double r=row[1]*(irregular?1+.13*Math.sin(a*3+row[0]*2)+.07*Math.cos(a*5):1);
                ring.add(new V(r*Math.cos(a),row[0],r*Math.sin(a)));
            }
            rings.add(ring);
        }
        if(profile[0][1]>0)face(faces,reversed(rings.getFirst()),color,Layer.CAPSID);
        for(int i=0;i<rings.size()-1;i++)for(int j=0;j<sides;j++) {
            int k=(j+1)%sides;
            var a=rings.get(i);var b=rings.get(i+1);
            if(profile[i][1]==0)face(faces,List.of(a.get(j),b.get(k),b.get(j)),color,Layer.CAPSID);
            else if(profile[i+1][1]==0)face(faces,List.of(a.get(j),a.get(k),b.get(j)),color,Layer.CAPSID);
            else face(faces,List.of(a.get(j),a.get(k),b.get(k),b.get(j)),color,Layer.CAPSID);
        }
        if(profile[profile.length-1][1]>0)face(faces,rings.getLast(),color,Layer.CAPSID);
    }
    private static List<V> reversed(List<V> vertices){var result=new ArrayList<>(vertices);Collections.reverse(result);return result;}
    static void face(List<Face> faces,List<V> vertices,int color,Layer layer) {
        if(vertices.size()<3)return;
        V normal=vertices.get(1).sub(vertices.get(0)).cross(vertices.get(2).sub(vertices.get(0))).unit();
        double shade=.74+.25*normal.dot(LIGHT);
        int shaded=color&0xff000000;
        for(int shift:new int[]{0,8,16})shaded|=(int)Math.min(255,((color>>>shift)&255)*shade)<<shift;
        faces.add(new Face(vertices,shaded,layer));
    }
    private static List<List<V>> platonic(boolean dodecahedron) {
        double phi=(1+Math.sqrt(5))/2;
        var vertices=new ArrayList<V>();
        if(dodecahedron)for(int x:new int[]{-1,1})for(int y:new int[]{-1,1})for(int z:new int[]{-1,1})
            vertices.add(new V(x,y,z));
        for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}) {
            double s=dodecahedron?1/phi:1;
            vertices.add(new V(0,a*s,b*phi));
            vertices.add(new V(a*s,b*phi,0));
            vertices.add(dodecahedron?new V(a*phi,0,b*s):new V(a*phi,0,b));
        }
        V top=new V(0,1,phi).unit(),side=new V(1,0,0),forward=side.cross(top);
        return hull(vertices.stream().map(v->{
            V p=v.unit().mul(.72);
            return dodecahedron?p:new V(p.dot(side),p.dot(top),p.dot(forward));
        }).toList());
    }
    /** Supporting-plane hull groups coplanar vertices, retaining true pentagons. */
    private static List<List<V>> hull(List<V> vertices) {
        var faces=new LinkedHashMap<List<Integer>,List<V>>();
        for(int i=0;i<vertices.size();i++)for(int j=i+1;j<vertices.size();j++)for(int k=j+1;k<vertices.size();k++) {
            V a=vertices.get(i),normal=vertices.get(j).sub(a).cross(vertices.get(k).sub(a));
            if(normal.length()<1e-8)continue;
            normal=normal.unit();double distance=normal.dot(a);
            boolean positive=false,negative=false;
            var coplanar=new ArrayList<Integer>();
            for(int n=0;n<vertices.size();n++) {
                double d=normal.dot(vertices.get(n))-distance;
                if(d>1e-7)positive=true;else if(d< -1e-7)negative=true;else coplanar.add(n);
            }
            if(positive && negative || faces.containsKey(coplanar))continue;
            if(positive)normal=normal.mul(-1);
            var polygon=new ArrayList<V>();V center=new V(0,0,0);
            for(int n:coplanar){polygon.add(vertices.get(n));center=center.add(vertices.get(n));}
            center=center.mul(1.0/polygon.size());V u=perpendicular(normal),v=normal.cross(u),c=center;
            polygon.sort(Comparator.comparingDouble(p->Math.atan2(p.sub(c).dot(v),p.sub(c).dot(u))));
            faces.put(List.copyOf(coplanar),List.copyOf(polygon));
        }
        return List.copyOf(faces.values());
    }
    private UiPreviewGeometry(){ }
}
