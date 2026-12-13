package net.mcreator.cbcgc.weapon;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayDeque;

/** Ограниченная история потока: дальний огонь помнит прежнее направление, ближний — новое. */
public final class CbcGcFlameFlow {
    public static final double STEP_TICKS=.25;
    public static final int MAX_STEPS_PER_FRAME=8, MAX_HISTORY=64;
    public record Pose(double time,Vec3 eye,Vec3 direction,double length) { }

    /** Sable usually provides world positions, but can expose plot-local poses during a move.
     * Project both points in that case, never rotate a world-space view a second time. */
    public static Pose worldPose(net.minecraft.world.level.Level level,double time,Vec3 eye,Vec3 direction,double length) {
        Vec3 world=net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,eye);
        if(!eye.equals(world))
            direction=net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,eye.add(direction)).subtract(world).normalize();
        return new Pose(time,world,direction,length);
    }

    public static double travelDelay(double along) {
        double f=Mth.clamp(along,0,1);
        return 6*f*(.35+.65*f);
    }
    public static int flameLifetime(double along,boolean core) {
        double f=Mth.clamp(along,0,1);
        return (core ? 2 : 3)+(int)Math.round((core ? 5 : 6)*f*f);
    }
    public static Pose interpolate(Pose a,Pose b,double time) {
        double t=b.time<=a.time ? 1 : Mth.clamp((time-a.time)/(b.time-a.time),0,1);
        return new Pose(time,a.eye.lerp(b.eye,t),direction(a.direction,b.direction,t),a.length+(b.length-a.length)*t);
    }
    private static Vec3 direction(Vec3 from,Vec3 to,double t) {
        Vec3 a=from.normalize(), b=to.normalize();
        double dot=Mth.clamp(a.dot(b),-1,1);
        if(dot>.9995) return a.lerp(b,t).normalize();
        if(dot<-.9995) {
            Vec3 axis=a.cross(new Vec3(0,1,0));
            if(axis.lengthSqr()<.001) axis=a.cross(new Vec3(1,0,0));
            return a.scale(Math.cos(Math.PI*t)).add(axis.normalize().cross(a).scale(Math.sin(Math.PI*t))).normalize();
        }
        double angle=Math.acos(dot), sine=Math.sin(angle);
        return a.scale(Math.sin((1-t)*angle)/sine).add(b.scale(Math.sin(t*angle)/sine)).normalize();
    }
    public static final class History {
        private final ArrayDeque<Pose> poses=new ArrayDeque<>();
        public void add(Pose pose) {
            if(!poses.isEmpty() && pose.time<=poses.getLast().time) return;
            poses.addLast(pose);
            while(poses.size()>MAX_HISTORY) poses.removeFirst();
        }
        public Pose sample(double time) {
            if(poses.isEmpty()) throw new IllegalStateException("No flame flow samples");
            Pose before=poses.getFirst();
            if(time<=before.time) return before;
            for(Pose after:poses) {
                if(after.time>=time) return interpolate(before,after,time);
                before=after;
            }
            return before;
        }
        public void clear() { poses.clear(); }
        public int size() { return poses.size(); }
    }
    /** Дробный бюджет не зависит от FPS: старое число частиц распределено по малым порциям. */
    public static final class Budget {
        private double credit;
        public int take(double amount) {
            credit+=amount;
            int count=(int)Math.floor(credit+1e-8);
            credit-=count;
            return count;
        }
    }
    private CbcGcFlameFlow() { }
}
