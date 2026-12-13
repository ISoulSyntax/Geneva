package net.mcreator.cbcgc.client;

/** Visual response to an observed movement, without exposing a diagnosis. Times in ms. */
final class ReflexMotion {
    static float angle(int amplitude,long elapsed) {
        if(elapsed<0 || elapsed>=800 || amplitude<=0)return 0;
        if(amplitude<=5)return amplitude*pulse(elapsed,230,320,480);
        if(amplitude<15)return amplitude*pulse(elapsed,175,365,760);
        if(amplitude<30)return amplitude*pulse(elapsed,65,215,640);
        if(amplitude==32)return amplitude*(pulse(elapsed,45,140,285)
                +.61f*pulse(elapsed,285,375,500)+.31f*pulse(elapsed,510,590,750));
        return amplitude*(pulse(elapsed,40,140,420)+.26f*pulse(elapsed,420,525,740));
    }

    private static float pulse(long t,int start,int peak,int end) {
        if(t<=start || t>=end)return 0;
        float u=t<=peak?(float)(t-start)/(peak-start):(float)(end-t)/(end-peak);
        return u*u*(3-2*u);
    }
    private ReflexMotion(){}
}
