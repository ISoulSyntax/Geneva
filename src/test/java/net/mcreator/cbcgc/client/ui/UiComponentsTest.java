package net.mcreator.cbcgc.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiComponentsTest {
    @Test void rotatedHitTestingRespectsScale() {
        assertTrue(UiItemGeometry.contains(100,55,100,50,20,10,1,90));
        assertFalse(UiItemGeometry.contains(109,50,100,50,20,10,1,90));
        assertTrue(UiItemGeometry.contains(109,50,100,50,20,10,2,90));
        assertFalse(UiItemGeometry.contains(100,50,100,50,20,10,0,0));
    }

    @Test void movementIsContinuousAndConvergesAfterRelease() {
        var motion=new UiItemMotion(0,0,0);
        motion.update(100,20,5,.016);
        assertTrue(motion.x()>0 && motion.x()<100);
        double before=motion.angle(),velocity=motion.angularVelocity();
        motion.update(100,20,0,.016);
        assertTrue(Math.abs(motion.angle()-before)<1);
        assertNotEquals(0,velocity);
        for(int i=0;i<500;i++)motion.update(100,20,0,.016);
        assertEquals(100,motion.x(),.001);
        assertEquals(0,motion.angle(),.001);
    }

    @Test void themeTransitionsIncludeAlphaAndClamp() {
        var a=new UiTheme(0xff000000,0,0,0,0,0);
        var b=new UiTheme(0xffffffff,0,0,0,0,0);
        assertEquals(0xff808080,UiTheme.blend(a,b,.5f).background());
        assertEquals(a,UiTheme.blend(a,b,-1));
        assertEquals(b,UiTheme.blend(a,b,2));
    }

    @Test void switchingMidTransitionDoesNotJump() {
        var a=new UiTheme(0xff000000,0,0,0,0,0);
        var b=new UiTheme(0xffffffff,0,0,0,0,0);
        var transition=new UiThemeTransition(a,400);
        transition.select(b,100);
        var middle=transition.at(300);
        transition.select(a,300);
        assertEquals(middle,transition.at(300));
        assertEquals(a,transition.at(700));
    }
}
