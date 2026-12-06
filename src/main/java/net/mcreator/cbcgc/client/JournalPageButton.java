package net.mcreator.cbcgc.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Ink-and-parchment page turn control, without vanilla stone button chrome. */
final class JournalPageButton extends Button {
    private final int direction;
    JournalPageButton(int x,int y,int direction,OnPress press) {
        super(x,y,22,18,Component.translatable(direction<0?"book.page.previous":"book.page.next"),
                press,DEFAULT_NARRATION);
        this.direction=direction;
    }
    @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float tick) {
        boolean hover=isHoveredOrFocused() && active;
        int x=getX(),y=getY(),ink=active?(hover?0xFF24160D:0xFF48301E):0x775C422C;
        if(hover) {
            g.fill(x+2,y+2,x+20,y+16,0x44F5DCAB);
            g.fill(x+3,y+15,x+19,y+16,0x88765238);
        }
        // A hand-inked arrow: stepped feathered head and a fine shaft.
        int tip=x+(direction>0?17:5);
        for(int i=0;i<5;i++) {
            int px=tip-direction*i;
            g.fill(px,y+8-i,px+1,y+10+i,ink);
        }
        g.fill(direction>0?x+5:x+9,y+8,direction>0?x+14:x+18,y+10,ink);
        g.fill(x+6,y+12,x+16,y+13,active?0x336B4932:0x116B4932);
    }
}
