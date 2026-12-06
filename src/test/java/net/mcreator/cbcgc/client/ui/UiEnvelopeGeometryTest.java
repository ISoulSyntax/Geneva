package net.mcreator.cbcgc.client.ui;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.cbcgc.client.ui.UiPreviewGeometry.*;

class UiEnvelopeGeometryTest {
    private List<Face> skin(String body,String outer) {
        return UiPreviewGeometry.mesh("dsdna",body,outer,"classic").faces().stream()
                .filter(f->f.layer()==Layer.ENVELOPE).toList();
    }
    @Test void lipidUsesRoundedSubdividedMembraneInsteadOfATintedCapsidCopy() {
        var skin=skin("icosahedral","lipid");
        assertTrue(skin.size()>80);
        double radius=.72*UiEnvelopeGeometry.scale("lipid",0);
        long onSphere=skin.stream().flatMap(f->f.vertices().stream())
                .filter(v->Math.abs(v.length()-radius)<1e-8).count();
        assertTrue(onSphere>600);
        assertTrue(skin.stream().flatMap(f->f.vertices().stream()).allMatch(v->v.length()>.72));
    }
    @Test void pseudoHasDifferentGeometryAndSurfaceReliefNotOnlyAnotherColor() {
        var lipid=skin("icosahedral","lipid").stream().map(Face::vertices).toList();
        var pseudo=skin("icosahedral","pseudo").stream().map(Face::vertices).toList();
        assertNotEquals(lipid,pseudo);
        double min=pseudo.stream().flatMap(List::stream).mapToDouble(V::length).min().orElseThrow();
        double max=pseudo.stream().flatMap(List::stream).mapToDouble(V::length).max().orElseThrow();
        assertTrue(max-min>.08);
    }
    @Test void doubleMembraneRetainsTwoDistinctSeparatedLayers() {
        var single=skin("icosahedral","lipid");
        var dual=skin("icosahedral","double_layer");
        assertEquals(2*single.size(),dual.size());
        for(int layer=0;layer<2;layer++) {
            double radius=.72*UiEnvelopeGeometry.scale("double_layer",layer);
            assertTrue(dual.stream().flatMap(f->f.vertices().stream())
                    .anyMatch(v->Math.abs(v.length()-radius)<1e-8));
        }
        assertTrue(UiEnvelopeGeometry.scale("double_layer",1)-UiEnvelopeGeometry.scale("double_layer",0)>.05);
    }
    @Test void membranesStayTranslucentAndDoNotModifyUnderlyingCapsidOrGenome() {
        for(String body:new String[]{"helical","icosahedral","bullet","brick","conical","pleomorphic"}) {
            var bare=UiPreviewGeometry.mesh("dsdna",body,"","").faces();
            for(String outer:new String[]{"lipid","pseudo","double_layer"}) {
                var dressed=UiPreviewGeometry.mesh("dsdna",body,outer,"");
                assertEquals(bare,dressed.faces().stream().filter(f->f.layer()!=Layer.ENVELOPE).toList());
                for(var face:dressed.faces())if(face.layer()==Layer.ENVELOPE) {
                    assertTrue(face.color()>>>24>0 && face.color()>>>24<100);
                    assertTrue(face.normal().length()>.9);
                    for(var v:face.vertices())assertTrue(Double.isFinite(v.length()));
                }
            }
        }
    }
    @Test void spikeRootsFollowTheRoundedOrIrregularNewSurface() {
        var capsid=UiPreviewGeometry.mesh("","icosahedral","","").faces();
        for(String outer:new String[]{"lipid","pseudo","double_layer"}) {
            var mesh=UiPreviewGeometry.mesh("dsdna","icosahedral",outer,"classic");
            for(int i=0;i<mesh.attachments().size();i++) {
                var attachment=mesh.attachments().get(i);
                var source=capsid.get(i*capsid.size()/mesh.attachments().size());
                V expected=UiEnvelopeGeometry.surface("icosahedral",outer,source.center());
                assertTrue(expected.sub(attachment.surface()).length()<1e-8);
                assertTrue(attachment.root().sub(attachment.surface()).dot(attachment.normal())<0);
                assertEquals(.012,attachment.root().sub(attachment.surface()).length(),1e-8);
            }
        }
    }
    @Test void membraneRimIsSoftAndNeverMakesTheInteriorOpaque() {
        var face=skin("icosahedral","lipid").getFirst();
        int center=UiPreviewSurfaceStyle.color(face,1,true)>>>24;
        int rim=UiPreviewSurfaceStyle.color(face,0,true)>>>24;
        assertTrue(rim>center);
        int previous=UiPreviewSurfaceStyle.color(face,-1,true)>>>24;
        for(int i=1;i<=200;i++) {
            int alpha=UiPreviewSurfaceStyle.color(face,-1+i/100.0,true)>>>24;
            assertTrue(alpha>0 && alpha<=120);
            assertTrue(Math.abs(alpha-previous)<=3);
            previous=alpha;
        }
    }
}
