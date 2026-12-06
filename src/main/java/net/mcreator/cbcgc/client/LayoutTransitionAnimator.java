package net.mcreator.cbcgc.client;

import java.util.List;
import java.util.stream.IntStream;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.*;
import net.mcreator.cbcgc.client.ResponsiveLayoutEngine.LayoutBounds;

/** A single interpolated snapshot is used for painting AND hit testing. */
public final class LayoutTransitionAnimator {
    private LayoutBounds from,to;
    private long started;
    private int duration;
    public void retarget(LayoutBounds current,LayoutBounds target,long now,int milliseconds) {
        from=current;to=target;started=now;duration=milliseconds;
    }
    public LayoutBounds at(long now) {
        if(to==null)return null;
        if(duration<=0 || now-started>=duration)return to;
        double t=Math.max(0,(now-started)/(double)duration);
        t=t*t*(3-2*t);
        return interpolate(from,to,t);
    }
    public static LayoutBounds interpolate(LayoutBounds a,LayoutBounds b,double t) {
        if(t<=0)return a;if(t>=1)return b;
        var x=a.panels();var y=b.panels();
        Rect workspace=r(x.workspace(),y.workspace(),t);
        Rect header=r(x.header(),y.header(),t);
        Rect structure=r(x.structure(),y.structure(),t);
        if(a.mode()!=b.mode() && (a.mode()==Mode.WIDE || b.mode()==Mode.WIDE)) {
            // Fold a sidebar into the existing header, not diagonally across the
            // workspace. Content/slot paths remain independent of this backing.
            int gap=Math.min(x.workspace().x()-x.structure().right(),y.workspace().x()-y.structure().right());
            gap=Math.max(3,Math.min(8,gap));
            int sidebarWidth=workspace.x()-header.x()-gap;
            structure=sidebarWidth>0?new Rect(header.x(),workspace.y(),sidebarWidth,workspace.height()):header;
        }
        Rect clear=r(a.clear(),b.clear(),t);
        Rect create=r(a.create(),b.create(),t);
        boolean fromStacked=a.clear().x()<a.create().right();
        boolean toStacked=b.clear().x()<b.create().right();
        if(fromStacked!=toStacked) {
            double settle=Math.max(0,Math.min(1,t*3-1));
            create=new Rect(n(a.create().x(),b.create().x(),settle),create.y(),
                    n(a.create().width(),b.create().width(),settle),create.height());
            // Lift, translate, settle: a direct diagonal would make the two
            // action buttons overlap halfway between row and column layouts.
            int safeY=Math.max(a.create().bottom(),b.create().bottom())+4;
            int cy=t<1.0/3?n(a.clear().y(),safeY,t*3):
                    t>2.0/3?n(safeY,b.clear().y(),t*3-2):safeY;
            int cx=n(a.clear().x(),b.clear().x(),Math.max(0,Math.min(1,t*3-1)));
            clear=new Rect(cx,cy,clear.width(),clear.height());
        }
        return new LayoutBounds(b.width(),b.height(),
                new Layout(b.mode(),header,structure,
                        workspace,r(x.information(),y.information(),t),r(x.inventory(),y.inventory(),t)),
                r(a.workspaceContent(),b.workspaceContent(),t),r(a.type(),b.type(),t),
                r(a.preview(),b.preview(),t),r(a.expandedPreview(),b.expandedPreview(),t),
                create,clear,r(a.progress(),b.progress(),t),
                r(a.theme(),b.theme(),t),r(a.effects(),b.effects(),t),r(a.effectContent(),b.effectContent(),t),
                rects(a.tabs(),b.tabs(),t),points(a.playerSlots(),b.playerSlots(),t),
                points(a.operationSlots(),b.operationSlots(),t),points(a.chassisSlots(),b.chassisSlots(),t),
                b.slotStep(),rects(a.rightTabs(),b.rightTabs(),t),r(a.informationContent(),b.informationContent(),t),
                r(a.inventoryItems(),b.inventoryItems(),t),r(a.equipment(),b.equipment(),t),
                r(a.controls(),b.controls(),t),b.selectionReason(),b.textMetrics());
    }
    private static int n(int a,int b,double t){return (int)Math.round(a+(b-a)*t);}
    private static Rect r(Rect a,Rect b,double t){return new Rect(n(a.x(),b.x(),t),n(a.y(),b.y(),t),n(a.width(),b.width(),t),n(a.height(),b.height(),t));}
    private static List<Rect> rects(List<Rect> a,List<Rect> b,double t) {
        return IntStream.range(0,b.size()).mapToObj(i->r(a.get(i),b.get(i),t)).toList();
    }
    private static List<Point> points(List<Point> a,List<Point> b,double t) {
        return IntStream.range(0,b.size()).mapToObj(i->new Point(n(a.get(i).x(),b.get(i).x(),t),n(a.get(i).y(),b.get(i).y(),t))).toList();
    }
}
