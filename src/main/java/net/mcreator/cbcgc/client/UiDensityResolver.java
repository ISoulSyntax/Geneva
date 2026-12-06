package net.mcreator.cbcgc.client;

public final class UiDensityResolver {
    public record Resolution(UiDensityMode selected,UiDensityMode effective,String reason) { }
    public static Resolution resolve(UiDensityMode selected,int width,int height,
            ResponsiveLayoutEngine.TextMetrics text) {
        if(selected!=UiDensityMode.AUTO)return new Resolution(selected,selected,"User preference; footer reflows without hiding views or resizing slots");
        for(var mode:new UiDensityMode[]{UiDensityMode.COMFORTABLE,UiDensityMode.NORMAL}) {
            var p=UiDensityProfile.of(mode);
            int minimumWidth=240+Math.max(text.informationMinimum(),p.preferredPanelWidth())+
                    2*p.outerPadding()+p.panelGap()+2*p.panelPadding();
            int minimumHeight=p.headerHeight()+94+180+2*p.outerPadding()+2*p.panelGap()+
                    2*p.sectionSpacing();
            if(width>=minimumWidth && height>=minimumHeight)
                return new Resolution(selected,mode,"Both axes fit measured labels, inventory and >=180px workspace");
        }
        return new Resolution(selected,UiDensityMode.COMPACT,"Width or height budget requires compact spacing; slots remain 16x16");
    }
    private UiDensityResolver(){ }
}
