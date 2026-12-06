package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiPreviewFitTest {
    @Test void fitHasNoFixed32PixelCapAndGrowsWithTheAvailableCanvas() {
        double small=UiPreviewFit.scale(150,90,"helical","enzymatic",15);
        double large=UiPreviewFit.scale(300,180,"helical","enzymatic",15);
        assertTrue(large>32);
        assertTrue(large>small*1.9);
    }
    @Test void defaultFitReserves84PercentOfTheLimitingDimension() {
        var e=UiPreviewFit.extents("helical","enzymatic");
        double radius=Math.hypot(e.x(),e.z()),pitch=Math.toRadians(15);
        double scale=UiPreviewFit.scale(160,100,"helical","enzymatic",15);
        double width=2*radius*scale;
        double height=2*(Math.cos(pitch)*e.y()+Math.sin(pitch)*radius)*scale;
        assertTrue(Math.max(width/156,height/96)>=.83);
        assertTrue(width<=156*.841 && height<=96*.841);
    }
    @Test void rotatedModelBoundsRemainInsideCanvasAtEveryCameraAngle() {
        for(String body:new String[]{"helical","bullet","brick","icosahedral"})
            for(String details:new String[]{"","enzymatic","glycan","double_lock"})
                for(int[] canvas:new int[][]{{106,70},{160,100},{300,400},{600,900}})
                    for(int pitch=-40;pitch<=70;pitch+=5)for(int yaw=0;yaw<360;yaw+=15) {
                        var e=UiPreviewFit.extents(body,details);
                        double scale=UiPreviewFit.scale(canvas[0],canvas[1],body,details,pitch);
                        double cy=Math.cos(Math.toRadians(yaw)),sy=Math.sin(Math.toRadians(yaw));
                        double cp=Math.cos(Math.toRadians(pitch)),sp=Math.sin(Math.toRadians(pitch));
                        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})for(int vy:new int[]{-1,1}) {
                            double x=(cy*sx*e.x()+sy*sz*e.z())*scale;
                            double y=(sp*sy*sx*e.x()+cp*vy*e.y()-sp*cy*sz*e.z())*scale;
                            assertTrue(Math.abs(x)<=canvas[0]/2.0-1);
                            assertTrue(Math.abs(y)<=canvas[1]/2.0-1);
                        }
                    }
    }
}
