package net.mcreator.cbcgc.bio;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Поза в модельных единицах. Часы — только рабочие тики, не время кадра/мира. */
public final class CbcGcBioArmKinematics {
    public static final float TUBE_MOUTH = 3.4F;
    public static final float RECEIVER_CENTER_Y = 20.3F;

    public record Arm(Vector3f base, Vector3f shoulder, Vector3f elbow,
                      Vector3f wrist, Vector3f center, Vector3f mouth, float tilt, boolean pouring) { }

    public static Arm pose(int index, float progress, boolean crafting) {
        float cz = 8;
        float spread = 5.7F;
        // From the front, +X is on the left. Keep each side arm on its own side of the stream.
        float side = index == 0 ? 1 : index == 1 ? -1 : 0;
        float stage = Math.min(2.9999F,progress*3);
        float t = stage-index;
        boolean active = crafting && t >= 0 && t < 1;
        float reach = active ? smooth(Math.min(t/.25F,(1-t)/.22F)) : 0;
        float pour = active ? smooth(Math.min((t-.23F)/.12F,(.88F-t)/.12F)) : 0;
        float energy = crafting ? smooth(progress/.04F)*smooth((1-progress)/.04F) : 0;
        float phase = progress*Mth.TWO_PI*9 + index*Mth.TWO_PI/3;
        float waiting = energy*(1-reach);

        Vector3f base = new Vector3f(8+side*spread,16,cz+(index<2 ? 3.2F : 6.4F));
        float lean = (18 + 5*Mth.sin(phase)*energy)*Mth.DEG_TO_RAD;
        float length = index<2 ? 6 : 9;
        Vector3f shoulder = new Vector3f(base).add(side*Mth.sin(lean)*length,
                Mth.cos(lean)*length,index==2 ? Mth.sin(lean)*length : .45F*Mth.sin(phase+.7F)*energy);
        Vector3f rest = new Vector3f(8+side*4.6F,index<2 ? 25.5F : 29,
                cz+(index<2 ? -1.8F : 2));
        // Остальные руки поднимаются и взбалтывают реагенты по разным орбитам.
        float clearance=smooth((stage-2)/.25F);
        rest.add((side*(1+2*clearance)+.65F*Mth.sin(phase))*waiting,(2+.65F*Mth.sin(phase*2))*waiting,
                .8F*Mth.cos(phase)*waiting);
        float tilt = (index==1 ? -1 : 1)*125*pour + 9*Mth.sin(phase)*waiting;
        float radians = tilt*Mth.DEG_TO_RAD;
        Vector3f target = new Vector3f(8+Mth.sin(radians)*TUBE_MOUTH,
                26.5F-Mth.cos(radians)*TUBE_MOUTH,cz);
        Vector3f center = new Vector3f(rest).lerp(target,reach);
        // Последний сегмент подходит сзади, а не сверху/к горлышку.
        Vector3f wrist = new Vector3f(center).add(0,0,1.25F);
        Vector3f elbow = new Vector3f(shoulder).lerp(wrist,.5F).add(
                side+.55F*Mth.sin(phase+.8F)*energy,
                1.8F+.65F*Mth.cos(phase*2)*energy,1.6F);
        Vector3f mouth = new Vector3f(center).add(-Mth.sin(radians)*TUBE_MOUTH,
                Mth.cos(radians)*TUBE_MOUTH,0);
        return new Arm(base,shoulder,elbow,wrist,center,mouth,tilt,active && t>.38F && t<.72F);
    }

    private static float smooth(float t) { t=Mth.clamp(t,0,1); return t*t*(3-2*t); }
    private CbcGcBioArmKinematics() { }
}
