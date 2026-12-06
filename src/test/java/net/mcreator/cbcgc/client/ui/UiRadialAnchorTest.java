package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiRadialAnchorTest {
    @Test void crossingZeroUsesTwoDegreesNotAFullTurn() {
        var anchor=new UiRadialAnchor(Math.toRadians(359));
        anchor.track(Math.toRadians(1),.05);
        assertTrue(Math.abs(UiRadialAnchor.shortestDelta(Math.toRadians(359),anchor.angle()))<Math.toRadians(2));
        assertTrue(UiRadialAnchor.shortestDelta(Math.toRadians(359),anchor.angle())>0);
        var reverse=new UiRadialAnchor(Math.toRadians(1));
        reverse.track(Math.toRadians(359),.05);
        assertTrue(UiRadialAnchor.shortestDelta(Math.toRadians(1),reverse.angle())<0);
    }
    @Test void crossingPlusMinusPiTracksContinuously() {
        var anchor=new UiRadialAnchor(Math.toRadians(179));
        anchor.track(Math.toRadians(-179),1.0/60);
        assertTrue(UiRadialAnchor.shortestDelta(Math.toRadians(179),anchor.angle())>0);
        assertTrue(Math.abs(UiRadialAnchor.shortestDelta(anchor.angle(),Math.toRadians(-179)))<Math.toRadians(2));
    }
    @Test void angularTrackingIsFrameRateIndependent() {
        double result=0;
        for(int fps:new int[]{30,60,144}) {
            var anchor=new UiRadialAnchor(-.8);
            for(int frame=0;frame<fps;frame++)anchor.track(1.2,1.0/fps);
            if(fps==30)result=anchor.angle();else assertEquals(result,anchor.angle(),1e-8);
        }
    }
    @Test void everyTrackedPointLiesOnTheRotatedHexagonPerimeter() {
        for(double rotation:new double[]{0,.12,-.15,1.3})
            for(int degrees=0;degrees<360;degrees+=3) {
                var anchor=new UiRadialAnchor(Math.toRadians(degrees));
                var point=anchor.point(120,70,16,rotation);
                double dx=(point.x()-120)/16,dy=(point.y()-70)/16;
                double x=dx*Math.cos(-rotation)-dy*Math.sin(-rotation);
                double y=dx*Math.sin(-rotation)+dy*Math.cos(-rotation);
                double nearest=Double.POSITIVE_INFINITY;
                for(int edge=0;edge<6;edge++) {
                    double a=-Math.PI/2+edge*Math.PI/3,b=a+Math.PI/3;
                    double ax=Math.cos(a),ay=Math.sin(a),ex=Math.cos(b)-ax,ey=Math.sin(b)-ay;
                    double side=ex*(y-ay)-ey*(x-ax);
                    assertTrue(side>=-1e-7,"Point left the icon's perimeter");
                    nearest=Math.min(nearest,Math.abs(side));
                }
                assertEquals(0,nearest,1e-7,"Anchor floats inside/outside instead of touching an edge");
            }
    }
}
