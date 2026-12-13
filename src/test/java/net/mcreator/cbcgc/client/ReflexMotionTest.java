package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReflexMotionTest {
    @Test void responsesReturnBeforeNextTapAndNeverBendBackwards() {
        for(int amplitude:new int[]{5,9,20,32,34}) {
            int pulses=0;
            float previous=0;
            for(int t=0;t<=800;t++) {
                float current=ReflexMotion.angle(amplitude,t);
                assertTrue(current>=0 && current<=amplitude);
                if(current>0 && previous==0)pulses++;
                previous=current;
            }
            assertEquals(0,previous);
            assertEquals(amplitude==32?3:amplitude==34?2:1,pulses);
        }
        assertTrue(ReflexMotion.angle(20,150)>0 && ReflexMotion.angle(9,150)==0);
    }
}
