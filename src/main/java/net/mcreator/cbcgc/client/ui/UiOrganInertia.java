package net.mcreator.cbcgc.client.ui;

/** Exponential displacement reservoir: conserves total movement and settles independently of FPS. */
public final class UiOrganInertia {
    private double pending;
    public double step(double input,double seconds,double settleSeconds) {
        if(!Double.isFinite(input) || !Double.isFinite(seconds) || seconds<0){reset();return 0;}
        if(settleSeconds<=0){reset();return input;}
        pending+=input;
        double fraction=-Math.expm1(-Math.min(seconds,.1)*3/settleSeconds);
        double output=pending*fraction;pending-=output;
        if(Math.abs(pending)<1e-7){output+=pending;pending=0;}
        return output;
    }
    public void reset(){pending=0;}
    public double pending(){return pending;}
}
