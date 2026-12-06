package net.mcreator.cbcgc.client.ui;

/** Time-based transition; switching again starts from the currently displayed palette. */
public final class UiThemeTransition {
    private UiTheme start,target;
    private long started;
    private final long duration;

    public UiThemeTransition(UiTheme initial,long durationMillis) {
        if(initial==null || durationMillis<=0)throw new IllegalArgumentException();
        start=target=initial;duration=durationMillis;
    }

    public UiTheme at(long now) {
        float t=Math.max(0,Math.min(1,(float)(now-started)/duration));
        return UiTheme.blend(start,target,t);
    }

    public void select(UiTheme theme,long now) {
        if(theme==null)throw new IllegalArgumentException();
        start=at(now);target=theme;started=now;
    }
}
