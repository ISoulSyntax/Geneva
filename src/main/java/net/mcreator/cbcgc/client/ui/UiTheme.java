package net.mcreator.cbcgc.client.ui;

/** Immutable ARGB palette; screen-specific effects remain the screen's concern. */
public record UiTheme(int background,int panel,int border,int accent,int text,int glow) {
    public static UiTheme blend(UiTheme from,UiTheme to,float progress) {
        float t=Math.max(0,Math.min(1,progress));
        return new UiTheme(color(from.background,to.background,t),color(from.panel,to.panel,t),
                color(from.border,to.border,t),color(from.accent,to.accent,t),
                color(from.text,to.text,t),color(from.glow,to.glow,t));
    }

    private static int color(int from,int to,float t) {
        int result=0;
        for(int shift=0;shift<=24;shift+=8) {
            int a=(from>>>shift)&255,b=(to>>>shift)&255;
            result|=Math.round(a+(b-a)*t)<<shift;
        }
        return result;
    }
}
