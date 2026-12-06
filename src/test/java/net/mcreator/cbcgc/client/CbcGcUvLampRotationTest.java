package net.mcreator.cbcgc.client;

import com.mojang.math.Axis;
import net.minecraft.client.resources.model.BlockModelRotation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcUvLampRotationTest {
    @Test void tubeMatchesBakedHousingForEveryAttachmentAndYaw() {
        for(int pitch:new int[]{0,90,180})for(int yaw:new int[]{0,90,180,270}) {
            var baked=BlockModelRotation.by(pitch,yaw).getRotation().getLeftRotation();
            var tube=new Quaternionf(Axis.YP.rotationDegrees(-yaw)).mul(Axis.XP.rotationDegrees(-pitch));
            for(var point:new Vector3f[]{new Vector3f(.25F,-.325F,0),new Vector3f(-.25F,-.325F,0),new Vector3f(0,-.325F,.04F)}) {
                var expected=new Vector3f(point).rotate(baked);
                var actual=new Vector3f(point).rotate(tube);
                assertEquals(expected.x,actual.x,1e-6,"x at "+pitch+"/"+yaw);
                assertEquals(expected.y,actual.y,1e-6,"y at "+pitch+"/"+yaw);
                assertEquals(expected.z,actual.z,1e-6,"z at "+pitch+"/"+yaw);
            }
        }
    }
}
