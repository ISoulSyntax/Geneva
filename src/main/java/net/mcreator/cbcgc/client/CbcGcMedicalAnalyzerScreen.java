package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.menu.CbcGcMedicalAnalyzerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CbcGcMedicalAnalyzerScreen extends AbstractContainerScreen<CbcGcMedicalAnalyzerMenu> {
    private Button action;
    public CbcGcMedicalAnalyzerScreen(CbcGcMedicalAnalyzerMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);imageWidth=212;imageHeight=202;inventoryLabelX=25;inventoryLabelY=103;
    }
    @Override protected void init() {
        super.init();
        action=addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.medical_analyzer.start"),b->{
            if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        }).bounds(leftPos+25,topPos+78,162,20).build());
    }
    @Override protected void containerTick() {
        super.containerTick();action.active=!menu.working() && !menu.finished();
        action.setMessage(Component.translatable(menu.ready()?"screen.cbc_gc.medical_analyzer.claim"
                :menu.finished()?"screen.cbc_gc.medical_analyzer.done":"screen.cbc_gc.medical_analyzer.start"));
    }
    @Override protected void renderBg(GuiGraphics g,float tick,int mouseX,int mouseY) {
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xFF100D12);
        g.fill(leftPos+2,topPos+2,leftPos+imageWidth-2,topPos+imageHeight-2,0xFF152126);
        for(var slot:menu.slots)g.fill(leftPos+slot.x-1,topPos+slot.y-1,leftPos+slot.x+17,topPos+slot.y+17,0xFF253B40);
        int fill=menu.data(1)>0?Math.min(28,28*menu.data(0)/menu.data(1)):0;
        g.fill(leftPos+88,topPos+61,leftPos+116,topPos+64,0xFF100D12);
        g.fill(leftPos+88,topPos+61,leftPos+88+fill,topPos+64,0xFF55D4C2);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,title,12,12,0xFFE8DDE0,false);
        g.drawString(font,Component.translatable("screen.cbc_gc.medical_analyzer.inputs",menu.data(3)),12,29,0xFFA9C0C0,false);
        g.drawString(font,Component.translatable(menu.working()?"screen.cbc_gc.medical_analyzer.running":"screen.cbc_gc.medical_analyzer.hint"),12,67,0xFFF0B35A,false);
        g.drawString(font,playerInventoryTitle,25,103,0xFFA99AA0,false);
    }
    @Override public void render(GuiGraphics g,int x,int y,float tick){super.render(g,x,y,tick);renderTooltip(g,x,y);}
}
