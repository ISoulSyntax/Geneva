package net.mcreator.cbcgc.particle.fog;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FogAnimationTest {
    @Test void opacityHasZeroEndsAndNoFrameSteps() {
        for(float phase:new float[]{0,1.3F,5}) {
            assertEquals(0,FogAnimation.opacity(0,100,phase));
            assertEquals(0,FogAnimation.opacity(100,100,phase));
            float previous=0;
            for(int i=1;i<=10000;i++) {
                float current=FogAnimation.opacity(i*.01F,100,phase);
                assertTrue(current>=0 && current<=1);
                assertTrue(Math.abs(current-previous)<.003F);
                previous=current;
            }
        }
    }
    @Test void scaleRemainsBoundedContinuousAndPhased() {
        for(float phase:new float[]{0,2,4}) {
            float previous=FogAnimation.scale(0,100,phase);
            for(int i=1;i<=10000;i++) {
                float size=FogAnimation.scale(i*.01F,100,phase);
                assertTrue(size>.8F && size<1.3F);
                assertTrue(Math.abs(size-previous)<.001F);
                previous=size;
            }
        }
        assertNotEquals(FogAnimation.scale(30,100,0),FogAnimation.scale(30,100,2));
    }
    @Test void lodAndDistanceFadeAreContinuousAndBounded() {
        for(var quality:FogQuality.values()) {
            assertEquals(0,FogAnimation.distanceFade(0,quality.distance));
            assertEquals(0,FogAnimation.distanceFade(quality.distance,quality.distance));
            double previous=1;
            for(int i=0;i<quality.distance*100;i++) {
                double distance=i/100D,lod=FogAnimation.lod(distance,quality);
                assertTrue(lod>0 && lod<=previous);previous=lod;
                float opacity=FogAnimation.distanceFade(distance,quality.distance);
                assertTrue(opacity>=0 && opacity<=1);
            }
            assertEquals(0,FogAnimation.lod(quality.distance+1,quality));
        }
    }
    @Test void fixedExpiryWheelNeverExceedsThePresetCap() {
        for(var quality:FogQuality.values()) {
            var budget=new FogBudget();
            for(int tick=0;tick<2000;tick++) {
                int births=0;
                for(int attempt=0;attempt<120;attempt++)if(budget.admit(tick,119,quality))births++;
                assertTrue(births<=quality.birthsPerTick);
                assertTrue(budget.activeLeases()<=quality.particles);
            }
            budget.advance(3000);assertEquals(0,budget.activeLeases());
        }
    }
    @Test void loweredPresetDoesNotAdmitMoreUntilExistingLeasesFade() {
        var budget=new FogBudget();
        for(int tick=0;tick<20;tick++)for(int i=0;i<80;i++)budget.admit(tick,119,FogQuality.ULTRA);
        assertTrue(budget.activeLeases()>FogQuality.LOW.particles);
        assertFalse(budget.admit(20,119,FogQuality.LOW));
        budget.advance(150);assertEquals(0,budget.activeLeases());
        assertTrue(budget.admit(150,80,FogQuality.LOW));
    }
    @Test void worldClockResetAndLongPausesDropLeases() {
        var budget=new FogBudget();
        budget.admit(500,100,FogQuality.HIGH);
        budget.advance(10);assertEquals(0,budget.activeLeases());
        budget.admit(10,100,FogQuality.HIGH);
        budget.reset();assertEquals(0,budget.activeLeases());
        assertThrows(IllegalArgumentException.class,()->budget.admit(10,999,FogQuality.HIGH));
    }
    @Test void veilHasStableOpacityPlateauAndSmallSizeChange() {
        for(float phase:new float[]{0,2,4}) {
            for(int age=32;age<=60;age++)
                assertEquals(1,FogAnimation.opacity(age,100,phase),.00001);
            for(int age=0;age<=100;age++) {
                float size=FogAnimation.scale(age,100,phase);
                assertTrue(size>=.968F && size<=1.032F);
                // Rotated 1.65 x .85 sheet fits conservative 2.2 radius.
                assertTrue(size*Math.hypot(1.65,.85)<2.2);
            }
        }
    }
}
