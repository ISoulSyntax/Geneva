package net.mcreator.cbcgc.client.ui;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.cbcgc.client.ui.UiPreviewGeometry.*;

class UiPreviewGeometryTest {
    @Test void icosahedronHasTwentyTrueTriangularFacesAndTwelveVertices() {
        var mesh=UiPreviewGeometry.mesh("","icosahedral","","");
        assertEquals(20,mesh.faces().size());
        assertTrue(mesh.faces().stream().allMatch(f->f.vertices().size()==3));
        assertEquals(12,mesh.faces().stream().flatMap(f->f.vertices().stream()).distinct().count());
        checkClosedHull(mesh);
    }
    @Test void dodecahedronRetainsTwelvePentagonalFacesRatherThanACube() {
        var mesh=UiPreviewGeometry.mesh("","dodecahedral","","");
        assertEquals(12,mesh.faces().size());
        assertTrue(mesh.faces().stream().allMatch(f->f.vertices().size()==5));
        assertEquals(20,mesh.faces().stream().flatMap(f->f.vertices().stream()).distinct().count());
        checkClosedHull(mesh);
    }
    private void checkClosedHull(Mesh mesh) {
        for(var face:mesh.faces()) {
            assertTrue(face.normal().dot(face.center())>0);
            for(var p:face.vertices())assertEquals(0,p.sub(face.center()).dot(face.normal()),1e-8);
            for(var other:mesh.faces())for(var p:other.vertices())
                assertTrue(p.sub(face.center()).dot(face.normal())<=1e-7);
        }
    }
    @Test void helicalShellIsShorterWiderAndTransparentWithInternalOpaqueGenome() {
        var shell=UiPreviewGeometry.mesh("","helical","","").extents();
        assertTrue(shell.y()<.70);
        assertTrue(shell.x()>.55 && shell.z()>.55);
        var mesh=UiPreviewGeometry.mesh("dsdna","helical","double_layer","enzymatic");
        for(var face:mesh.faces()) {
            int alpha=face.color()>>>24;
            if(face.layer()==Layer.CAPSID || face.layer()==Layer.ENVELOPE)assertTrue(alpha>0 && alpha<140);
            if(face.layer()==Layer.GENOME) {
                assertEquals(255,alpha);
                for(var p:face.vertices()) {
                    assertTrue(distanceToHelix(p,1)<.060,()->"Genome not inside a capsid turn: "+p);
                    assertTrue(Math.abs(p.y())<.60);
                }
            }
        }
        assertTrue(mesh.faces().stream().anyMatch(f->f.layer()==Layer.GENOME));
    }
    @Test void genomeDoesNotPenetrateTheFacetedShell() {
        for(String body:new String[]{"icosahedral","dodecahedral","brick","conical","bullet"}) {
            var mesh=UiPreviewGeometry.mesh("dsdna",body,"","");
            var shell=mesh.faces().stream().filter(f->f.layer()==Layer.CAPSID).toList();
            for(var f:mesh.faces())if(f.layer()==Layer.GENOME)for(var p:f.vertices())for(var surface:shell) {
                V normal=surface.normal();
                if(normal.dot(surface.center())<0)normal=normal.mul(-1);
                assertTrue(p.sub(surface.center()).dot(normal)<=1e-7,()->"Genome outside "+body+" at "+p);
            }
        }
    }
    @Test void spikesAreShortSmallDetailsAndExtentsComeFromActualMesh() {
        for(String body:new String[]{"helical","icosahedral","bullet","brick","conical","pleomorphic"}) {
            var without=UiPreviewGeometry.mesh("ssrna",body,"double_layer","");
            var decorated=UiPreviewGeometry.mesh("ssrna",body,"double_layer","enzymatic");
            var a=without.extents();var b=decorated.extents();
            assertTrue(b.x()-a.x()<=.20 && b.y()-a.y()<=.20 && b.z()-a.z()<=.20);
            var fit=UiPreviewFit.extents(body,"double_layer","enzymatic");
            assertEquals(b,fit);
            for(var f:decorated.faces())for(var p:f.vertices()) {
                assertTrue(Double.isFinite(p.x()) && Double.isFinite(p.y()) && Double.isFinite(p.z()));
                assertTrue(f.normal().length()>.9);
            }
        }
    }
    @Test void bodiesHaveDifferentSilhouettesAndCachedImmutableGeometry() {
        var bullet=UiPreviewGeometry.mesh("","bullet","","");
        var cone=UiPreviewGeometry.mesh("","conical","","");
        var brick=UiPreviewGeometry.mesh("","brick","","");
        var irregular=UiPreviewGeometry.mesh("","pleomorphic","","");
        for(var mesh:List.of(bullet,cone,brick,irregular))assertTrue(mesh.faces().size()>6);
        assertNotEquals(bullet.extents(),cone.extents());
        assertNotEquals(brick.extents(),irregular.extents());
        assertSame(bullet,UiPreviewGeometry.mesh("","bullet","",""));
        assertThrows(UnsupportedOperationException.class,()->bullet.faces().clear());
    }
    @Test void missingCapsidDoesNotRenderAGhostShellAroundAnIsolatedGenome() {
        var mesh=UiPreviewGeometry.mesh("dsdna","","","");
        assertTrue(mesh.faces().stream().allMatch(f->f.layer()==Layer.GENOME));
        assertEquals(mesh.extents(),UiPreviewFit.extents("","",""));
    }
    @Test void icosahedronHasThirtyEqualEdgesAndCorrectEulerCharacteristic() {
        var mesh=UiPreviewGeometry.mesh("","icosahedral","","");
        var vertices=mesh.faces().stream().flatMap(f->f.vertices().stream()).distinct().toList();
        var edges=new java.util.HashSet<java.util.Set<V>>();
        double length=mesh.faces().getFirst().vertices().get(0).sub(mesh.faces().getFirst().vertices().get(1)).length();
        for(var f:mesh.faces())for(int i=0;i<3;i++) {
            V a=f.vertices().get(i),b=f.vertices().get((i+1)%3);
            assertEquals(length,a.sub(b).length(),1e-8);
            edges.add(java.util.Set.of(a,b));
        }
        assertEquals(30,edges.size());
        assertEquals(2,vertices.size()-edges.size()+mesh.faces().size());
        assertEquals(.72,vertices.stream().mapToDouble(V::y).max().orElseThrow(),1e-8);
    }
    @Test void helicalAttachmentsUseActualTurnsAndRootsPenetrateTheSurface() {
        for(String outer:new String[]{"","lipid","double_layer"})
            for(String style:new String[]{"classic","enzymatic","glycan","double_lock"}) {
                var mesh=UiPreviewGeometry.mesh("ssrna_plus","helical",outer,style);
                double coat=outer.equals("double_layer")?1.12:outer.isEmpty()?1:1.055;
                assertEquals(12,mesh.attachments().size());
                for(var attachment:mesh.attachments()) {
                    assertEquals(.095*coat,distanceToHelix(attachment.surface(),coat),.003);
                    assertTrue(distanceToHelix(attachment.root(),coat)<.095*coat-.006);
                    assertTrue(attachment.root().sub(attachment.surface()).dot(attachment.normal())<0);
                }
            }
    }
    @Test void surfaceStylesHaveDifferentMeshesRatherThanOnlyDifferentColors() {
        var shapes=new java.util.HashSet<List<List<V>>>();
        for(String style:new String[]{"classic","enzymatic","glycan","double_lock"}) {
            var mesh=UiPreviewGeometry.mesh("","icosahedral","",style);
            shapes.add(mesh.faces().stream().filter(f->f.layer()==Layer.SPIKE).map(Face::vertices).toList());
        }
        assertEquals(4,shapes.size());
    }
    @Test void genomeStylesHaveDifferentPackingInsideHelicalCapsid() {
        var shapes=new java.util.HashSet<List<List<V>>>();
        for(String genome:new String[]{"dsdna","ssdna","dsrna","ssrna_plus","ssrna_minus","ssrna_rt"}) {
            var mesh=UiPreviewGeometry.mesh(genome,"helical","","");
            var faces=mesh.faces().stream().filter(f->f.layer()==Layer.GENOME).toList();
            shapes.add(faces.stream().map(Face::vertices).toList());
            for(var f:faces)for(var v:f.vertices())assertTrue(distanceToHelix(v,1)<.060);
        }
        assertEquals(6,shapes.size());
    }
    @Test void bulletIsSmallerAndAutomaticFitDoesNotCancelTheSizeDifference() {
        var bullet=UiPreviewGeometry.mesh("","bullet","","").extents();
        assertTrue(bullet.x()<.38 && bullet.y()<.55);
        double fit=UiPreviewFit.scale(240,240,"bullet","","",0);
        double occupancy=2*Math.hypot(bullet.x(),bullet.z())*fit/236;
        assertTrue(occupancy<.71);
    }
    @Test void polyhedronBackFacesAreFaintWithoutChangingGenomeOpacity() {
        var shell=UiPreviewGeometry.mesh("","icosahedral","","").faces().getFirst();
        assertTrue((UiPreviewSurfaceStyle.color(shell,1,true)>>>24)>4*(UiPreviewSurfaceStyle.color(shell,-1,true)>>>24));
        var genome=UiPreviewGeometry.mesh("dsdna","icosahedral","","").faces().stream()
                .filter(f->f.layer()==Layer.GENOME).findFirst().orElseThrow();
        assertEquals(255,UiPreviewSurfaceStyle.color(genome,-1,true)>>>24);
    }
    private static double distanceToHelix(V point,double scale) {
        double closest=Double.POSITIVE_INFINITY;
        V a=UiPreviewGeometry.helixPoint(0).mul(scale);
        // Distance to the actual sampled capsid centerline, not a hollow cylinder.
        for(int i=1;i<=128;i++) {
            V b=UiPreviewGeometry.helixPoint(i/128.0).mul(scale),delta=b.sub(a);
            double t=Math.max(0,Math.min(1,point.sub(a).dot(delta)/delta.dot(delta)));
            closest=Math.min(closest,point.sub(a.add(delta.mul(t))).length());
            a=b;
        }
        return closest;
    }
}
