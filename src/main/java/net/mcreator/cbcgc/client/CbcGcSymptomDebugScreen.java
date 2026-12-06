package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.bio.CbcGcSymptomDebug;
import net.mcreator.cbcgc.bio.CbcGcSymptomModules;
import net.mcreator.cbcgc.network.CbcGcSymptomDebugPayload;
import net.mcreator.cbcgc.network.CbcGcSymptomDebugOpenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Scrollable symptom catalog with a level selector; the server performs each debug trigger. */
public final class CbcGcSymptomDebugScreen extends Screen {
    private int level=5;
    private int firstRow;
    private int visibleRows;
    private CbcGcSymptomDebugScreen(){super(Component.translatable("screen.cbc_gc.symptom_debug.title"));}

    public static void accept(CbcGcSymptomDebugOpenPayload payload) {
        if(Minecraft.getInstance().player!=null)
            Minecraft.getInstance().setScreen(new CbcGcSymptomDebugScreen());
    }

    @Override protected void init(){
        clearWidgets();
        int top=30, gap=4, selectorWidth=38;
        int total=5*selectorWidth+4*gap, left=(width-total)/2;
        addRenderableWidget(Button.builder(Component.literal("I"),b->select(1)).bounds(left,top,selectorWidth,20).build());
        addRenderableWidget(Button.builder(Component.literal("II"),b->select(2)).bounds(left+selectorWidth+gap,top,selectorWidth,20).build());
        addRenderableWidget(Button.builder(Component.literal("III"),b->select(3)).bounds(left+2*(selectorWidth+gap),top,selectorWidth,20).build());
        addRenderableWidget(Button.builder(Component.literal("IV"),b->select(4)).bounds(left+3*(selectorWidth+gap),top,selectorWidth,20).build());
        addRenderableWidget(Button.builder(Component.literal("V"),b->select(5)).bounds(left+4*(selectorWidth+gap),top,selectorWidth,20).build());
        int bodyTop=62, bodyBottom=height-43;
        visibleRows=Math.max(1,(bodyBottom-bodyTop)/23);
        int columns=3, start=firstRow*columns, end=Math.min(CbcGcSymptomModules.ALL.size(),start+visibleRows*columns);
        int buttonGap=5, buttonWidth=Math.min(190,(width-32-2*buttonGap)/columns);
        int rowHeight=21, gridWidth=columns*buttonWidth+(columns-1)*buttonGap, gridLeft=(width-gridWidth)/2;
        for(int i=start;i<end;i++){
            var symptom=CbcGcSymptomModules.ALL.get(i);
            var mod=findModule(symptom.id());
            Component localizedName=Component.translatable(mod==null?"module.cbc_gc."+symptom.id():mod.translationKey());
            CbcGcSymptomDebug.Support status=CbcGcSymptomDebug.status(symptom.id(),level);
            String marker=status==CbcGcSymptomDebug.Support.FULL?"✓ ":"… ";
            Component name=Component.literal(marker+localizedName.getString());
            int x=gridLeft+(i%columns)*(buttonWidth+buttonGap), y=bodyTop+((i-start)/columns)*23;
            addRenderableWidget(Button.builder(name,b->trigger(symptom.id())).bounds(x,y,buttonWidth,rowHeight)
                    .tooltip(Tooltip.create(Component.translatable("tooltip.cbc_gc.symptom."+symptom.id()+"."+level))).build());
        }
        int controlsY=height-35;
        addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.symptom_debug.previous"),b->page(-1))
                .bounds(Math.max(8,width/2-150),controlsY,110,20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.symptom_debug.next"),b->page(1))
                .bounds(width/2-55,controlsY,110,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.close"),b->onClose())
                .bounds(Math.min(width-118,width/2+65),controlsY,110,20).build());
    }

    private static CbcGcPathogenModules.Module findModule(String id){
        return CbcGcPathogenModules.MVP.stream().filter(module->module.id().equals(id)).findFirst().orElse(null);
    }
    private void select(int selected){level=selected;init();}
    private void page(int direction){
        int maxRows=(CbcGcSymptomModules.ALL.size()+2)/3;
        firstRow=Math.max(0,Math.min(maxRows-visibleRows,firstRow+direction*visibleRows));
        init();
    }
    private void trigger(String id){
        PacketDistributor.sendToServer(new CbcGcSymptomDebugPayload(false,id,level));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        graphics.fill(0,0,width,height,0xC010141A);
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        renderBackground(graphics,mouseX,mouseY,partial);
        graphics.drawCenteredString(font,title,width/2,9,0xFFFFFF);
        graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.symptom_debug.level",level),width/2,53,0xFFD47A);
        graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.symptom_debug.hint"),width/2,height-49,0xB8C5D1);
        super.render(graphics,mouseX,mouseY,partial);
    }
}
