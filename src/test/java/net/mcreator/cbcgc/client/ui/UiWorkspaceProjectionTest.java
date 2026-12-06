package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.client.ResponsiveLayoutEngine;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspaceProjectionTest {
    @Test void contactsMatchVisibleIconsOnBothAxesAtGuiScaleTwoAndFour() {
        for(int guiScale:new int[]{2,4})
            for(double zoom:new double[]{.5,1,1.8}) {
                var camera=new UiWorkspaceViewport();camera.zoomAt(.5,.5,zoom);
                var p=new UiWorkspaceProjection(ResponsiveLayoutEngine.calculate(1920/guiScale,1080/guiScale).workspaceContent(),camera);
                for(boolean vertical:new boolean[]{false,true}) {
                    double[] x={430,vertical?430:431},y={210,vertical?211:210};boolean[] present={true,true};
                    UiWorkspaceCollisions.resolve(x,y,present,0,p.contactWidth(),p.contactHeight());
                    double dx=Math.abs(p.screenX(x[0]+16)-p.screenX(x[1]+16));
                    double dy=Math.abs(p.screenY(y[0]+16)-p.screenY(y[1]+16));
                    double separation=vertical?dy:dx;
                    assertEquals(40*camera.zoom(),separation,1e-5,
                            "Contact must not stretch with panel aspect ratio or GUI Scale");
                    assertTrue(separation>p.itemSize());
                    assertTrue(separation-p.itemSize()<=8*camera.zoom()+1e-5,
                            "Do not leave a large invisible gap at GUI Scale 2");
                }
            }
    }
    @Test void animatedContactsRemainSeparateInScreenSpaceAfterResizing() {
        var camera=new UiWorkspaceViewport();
        double[] x={430,432,434},y={210,211,213};boolean[] present={true,true,true};
        var motion=new UiWorkspaceMotion(x,y);
        for(var size:new int[][]{{960,540},{480,270},{960,540},{480,270}}) {
            var p=new UiWorkspaceProjection(ResponsiveLayoutEngine.calculate(size[0],size[1]).workspaceContent(),camera);
            for(int frame=0;frame<60;frame++) {
                motion.updateColliding(x,y,present,0,1.0/60,p.contactWidth(),p.contactHeight());
                for(int i=0;i<3;i++)for(int j=i+1;j<3;j++) {
                    var a=motion.item(i);var b=motion.item(j);
                    double dx=Math.abs(p.screenX(a.x()+16)-p.screenX(b.x()+16));
                    double dy=Math.abs(p.screenY(a.y()+16)-p.screenY(b.y()+16));
                    assertTrue(dx>=40-1e-5 || dy>=40-1e-5,"Projected icons overlap");
                }
            }
        }
    }
    @Test void resizePreservesCameraObjectUnitsAndHitTesting() {
        var camera=new UiWorkspaceViewport();
        camera.zoomAt(.2,.7,1.8);
        camera.pan(.3,-.4);
        double zoom=camera.zoom(),cx=camera.screenX(0),cy=camera.screenY(0);
        for(var size:new int[][]{{320,240},{640,360},{960,540},{1720,720},{1280,1024},{320,240}}) {
            var projection=new UiWorkspaceProjection(ResponsiveLayoutEngine.calculate(size[0],size[1]).workspaceContent(),camera);
            for(double x:new double[]{298,315,500,624})for(double y:new double[]{86,120,240,348}) {
                assertEquals(x,projection.worldX(projection.screenX(x)),1e-8);
                assertEquals(y,projection.worldY(projection.screenY(y)),1e-8);
                assertEquals(32*zoom,projection.itemSize(),1e-8);
            }
            assertEquals(zoom,camera.zoom());assertEquals(cx,camera.screenX(0));assertEquals(cy,camera.screenY(0));
        }
    }

    @Test void zoomStaysAnchoredToPointerInAnyPanel() {
        var camera=new UiWorkspaceViewport();
        var projection=new UiWorkspaceProjection(ResponsiveLayoutEngine.calculate(1720,720).workspaceContent(),camera);
        double x=800,y=250,wx=projection.worldX(x),wy=projection.worldY(y);
        camera.zoomAt(projection.normalizedX(x),projection.normalizedY(y),1.2);
        assertEquals(wx,projection.worldX(x),1e-8);
        assertEquals(wy,projection.worldY(y),1e-8);
    }

    @Test void resetCameraFitsSavedModuleExtremesEvenAtGuiScaleFour() {
        var camera=new UiWorkspaceViewport();
        for(var size:new int[][]{{480,270},{320,240},{640,360},{960,540},{1720,720}}) {
            var bounds=ResponsiveLayoutEngine.calculate(size[0],size[1]).workspaceContent();
            var p=new UiWorkspaceProjection(bounds,camera);
            for(double x:new double[]{314,640})for(double y:new double[]{102,364}) {
                double sx=p.screenX(x),sy=p.screenY(y),half=p.itemSize()/2;
                assertTrue(sx-half>=bounds.x() && sx+half<=bounds.right());
                assertTrue(sy-half>=bounds.y() && sy+half<=bounds.bottom());
                assertEquals(5,p.screenX(x+p.worldDeltaX(5))-sx,1e-8);
                assertEquals(5,p.screenY(y+p.worldDeltaY(5))-sy,1e-8);
            }
        }
    }
}
