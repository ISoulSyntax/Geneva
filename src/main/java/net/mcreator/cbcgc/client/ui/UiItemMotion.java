package net.mcreator.cbcgc.client.ui;

/**
 * Client-only visual motion. The owner keeps authoritative positions and item
 * ownership separately; this class never sends packets or changes inventory.
 */
public final class UiItemMotion {
    private double x,y,angle,angularVelocity;

    public UiItemMotion(double x,double y,double angle) {
        this.x=x;this.y=y;this.angle=angle;
    }

    public void update(double targetX,double targetY,double targetAngle,double seconds) {
        double dt=Math.max(0,Math.min(.05,seconds));
        double follow=1-Math.exp(-9*dt);
        x+=(targetX-x)*follow;
        y+=(targetY-y)*follow;
        angularVelocity+=(targetAngle-angle)*45*dt;
        angularVelocity*=Math.exp(-7*dt);
        angle+=angularVelocity*dt;
    }

    public double x(){return x;}
    void contactPosition(double x,double y){this.x=x;this.y=y;}
    public double y(){return y;}
    public double angle(){return angle;}
    public double angularVelocity(){return angularVelocity;}
}
