package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.menu.CbcGcBloodAnalyzerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CbcGcBloodAnalyzerScreen extends AbstractContainerScreen<CbcGcBloodAnalyzerMenu> {
    private Button start;
    public CbcGcBloodAnalyzerScreen(CbcGcBloodAnalyzerMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title); imageWidth=212; imageHeight=202; inventoryLabelX=25; inventoryLabelY=103;
    }
    @Override protected void init() {
        super.init();
        start=addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.analyzer.start"),b->{
            if(minecraft!=null && minecraft.gameMode!=null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        }).bounds(leftPos+25,topPos+78,162,20).build());
    }
    @Override protected void containerTick() { super.containerTick(); start.active=!menu.working(); }
    @Override protected void renderBg(GuiGraphics g,float tick,int mouseX,int mouseY) {
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xFF100D12);
        g.fill(leftPos+2,topPos+2,leftPos+imageWidth-2,topPos+imageHeight-2,0xFF21151B);
        g.fill(leftPos+2,topPos+2,leftPos+imageWidth-2,topPos+3,0xFFC72B3B);
        for(var slot:menu.slots) g.fill(leftPos+slot.x-1,topPos+slot.y-1,leftPos+slot.x+17,topPos+slot.y+17,0xFF321B24);
        int fill=menu.data(1)>0?Math.min(28,28*menu.data(0)/menu.data(1)):0;
        g.fill(leftPos+96,topPos+48,leftPos+124,topPos+58,0xFF100D12);
        g.fill(leftPos+96,topPos+48,leftPos+96+fill,topPos+58,0xFFF04A55);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,title,12,12,0xFFE8DDE0,false);
        g.drawString(font,Component.translatable("screen.cbc_gc.analyzer.inputs",menu.data(3)),12,29,0xFFA99AA0,false);
        g.drawString(font,playerInventoryTitle,25,103,0xFFA99AA0,false);
        g.drawString(font,Component.translatable(menu.working()?"screen.cbc_gc.analyzer.running":"screen.cbc_gc.analyzer.hint"),12,66,0xFFF0B35A,false);
    }
    @Override public void render(GuiGraphics g,int x,int y,float tick) { super.render(g,x,y,tick); renderTooltip(g,x,y); }
}
