package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.menu.CbcGcReferenceStationMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CbcGcReferenceStationScreen extends AbstractContainerScreen<CbcGcReferenceStationMenu> {
    private Button start;
    public CbcGcReferenceStationScreen(CbcGcReferenceStationMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);imageWidth=212;imageHeight=220;inventoryLabelX=25;inventoryLabelY=121;
    }
    @Override protected void init() {
        super.init();
        start=addRenderableWidget(Button.builder(Component.translatable("reference.cbc_gc.start"),b->{
            if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        }).bounds(leftPos+25,topPos+94,162,20).build());
    }
    @Override protected void containerTick(){super.containerTick();start.active=!menu.working();}
    @Override protected void renderBg(GuiGraphics g,float tick,int mouseX,int mouseY) {
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xFF100D12);
        g.fill(leftPos+2,topPos+2,leftPos+imageWidth-2,topPos+imageHeight-2,0xFF152126);
        for(var slot:menu.slots)g.fill(leftPos+slot.x-1,topPos+slot.y-1,leftPos+slot.x+17,topPos+slot.y+17,0xFF253B40);
        int fill=menu.data(1)>0?Math.min(162,162*menu.data(0)/menu.data(1)):0;
        g.fill(leftPos+25,topPos+76,leftPos+187,topPos+80,0xFF100D12);
        g.fill(leftPos+25,topPos+76,leftPos+25+fill,topPos+80,0xFF55D4C2);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,title,8,10,0xFFE8DDE0,false);
        for(int i=0;i<4;i++)g.drawString(font,Component.translatable("reference.cbc_gc.slot"+i),20+i*48,38,0xFFA9C0C0,false);
        g.drawString(font,Component.translatable(menu.working()
                ?(menu.data(3)!=0?"reference.cbc_gc.running":"reference.cbc_gc.no_rotation")
                :"reference.cbc_gc.cost"),12,24,0xFFF0B35A,false);
        g.drawString(font,Component.translatable("reference.cbc_gc.drive"),12,83,0xFF76BEDB,false);
        g.drawString(font,playerInventoryTitle,25,121,0xFFA99AA0,false);
    }
    // Container backgrounds draw the panel here; omit only Screen's world blur, not renderBg.
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){renderBg(g,tick,x,y);}
    @Override protected void renderTooltip(GuiGraphics g,int x,int y) {
        super.renderTooltip(g,x,y);
        int index=menu.slots.indexOf(hoveredSlot);
        if(index>=0 && index<4 && !hoveredSlot.hasItem())
            g.renderTooltip(font,Component.translatable("reference.cbc_gc.help"+index),x,y);
    }
    @Override public void render(GuiGraphics g,int x,int y,float tick){super.render(g,x,y,tick);renderTooltip(g,x,y);}
}
