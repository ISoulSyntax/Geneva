package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing;
import net.minecraft.client.gui.GuiGraphics;

/** Cached horizontal graphite runs; empty pixels never overwrite paper or printed sheets. */
final class JournalDrawingCanvas {
    byte[] pixels;
    private List<int[]> runs;
    JournalDrawingCanvas(byte[] pixels){this.pixels=pixels.clone();}
    void replace(byte[] pixels){this.pixels=pixels.clone();runs=null;}
    void stroke(CbcGcJournalDrawing.Segment segment,boolean erase) {
        CbcGcJournalDrawing.apply(pixels,segment,erase);runs=null;
    }
    void render(GuiGraphics g,int x,int y) {
        render(g,x,y,0,0,CbcGcJournalDrawing.WIDTH,CbcGcJournalDrawing.HEIGHT);
    }
    void render(GuiGraphics g,int x,int y,int minX,int minY,int maxX,int maxY) {
        if(runs==null) {
            var result=new ArrayList<int[]>();
            for(int row=0;row<CbcGcJournalDrawing.HEIGHT;row++) {
                int start=-1;
                for(int col=0;col<=CbcGcJournalDrawing.WIDTH;col++) {
                    boolean on=col<CbcGcJournalDrawing.WIDTH && CbcGcJournalDrawing.pixel(pixels,col,row);
                    if(on && start<0)start=col;
                    if(!on && start>=0){result.add(new int[]{start,row,col});start=-1;}
                }
            }
            runs=List.copyOf(result);
        }
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(.5f,.5f,1);
        for(var run:runs)if(run[1]>=minY && run[1]<maxY && run[2]>minX && run[0]<maxX)
            g.fill(Math.max(minX,run[0]),run[1],Math.min(maxX,run[2]),run[1]+1,0xC541382F);
        g.pose().popPose();
    }
}
