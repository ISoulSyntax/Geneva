package net.mcreator.cbcgc.client;

import java.util.Locale;
import net.mcreator.cbcgc.bio.CbcGcTreatment.Aid;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.CbcGcMedicalCardPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class CbcGcMedicalCardScreen extends Screen {
    static final ResourceLocation BOARD=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/lab_clipboard.png");
    private final CbcGcMedicalCardPayload card;
    private int x,y,opened;

    private CbcGcMedicalCardScreen(CbcGcMedicalCardPayload card) {
        super(Component.translatable("item.cbc_gc.medical_card"));
        this.card=card;
    }
    public static void open(CbcGcMedicalCardPayload card) {
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.screen==null)mc.setScreen(new CbcGcMedicalCardScreen(card));
    }
    @Override protected void init(){
        x=(width-280)/2;y=(height-220)/2;
        if(opened==0 && minecraft.player!=null)opened=minecraft.player.tickCount;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,b->onClose()).bounds(x+83,y+184,114,18).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick) {
        var p=minecraft.player;
        if(p==null)return;
        g.blit(BOARD,x,y,0,0,280,220,280,220);
        g.renderItem(CbcGcModItems.MEDICAL_CARD.get().getDefaultInstance(),x+20,y+16);
        g.drawCenteredString(font,title,x+140,y+20,0xfffcf2d5);
        PlayerFaceRenderer.draw(g,p.getSkin(),x+33,y+40,26);
        g.drawString(font,p.getGameProfile().getName(),x+65,y+45,0xff33313b,false);
        var label=Component.translatable("screen.cbc_gc.journal.immune_label").append(" "+card.code());
        float scale=Math.min(1f,188f/Math.max(1,font.width(label)));
        g.pose().pushPose();g.pose().translate(x+65,y+57,0);g.pose().scale(scale,scale,1);
        g.drawString(font,label,0,0,0xff26584e,false);g.pose().popPose();
        int elapsed=(p.tickCount-opened)/20;
        StringBuilder slots=new StringBuilder();
        for(String pair:card.code().split(" ")) {
            int seconds=card.timers().getInt(pair)-elapsed;
            if(seconds>0)slots.append(String.format(Locale.ROOT,"  %s %d:%02d:%02d",pair,seconds/3600,seconds/60%60,seconds%60));
        }
        if(!slots.isEmpty())g.drawString(font,Component.translatable("lab.cbc_gc.vaccines").append(slots.toString()),x+33,y+72,0xff26584e,false);
        int top=slots.isEmpty()?73:85;
        g.drawString(font,Component.translatable("lab.cbc_gc.timers"),x+33,y+top,0xff34695d,false);
        int row=0;
        for(var aid:Aid.values()) {
            int left=card.timers().getInt(aid.id)-elapsed;
            if(left<=0)continue;
            int line=y+top+13+row++*13;
            var drug=CbcGcModItems.PHARMACY.get(aid.id+"_tablet");
            if(drug!=null) {
                g.pose().pushPose();g.pose().translate(x+32,line-2,0);g.pose().scale(.75f,.75f,1);
                g.renderItem(drug.get().getDefaultInstance(),0,0);g.pose().popPose();
            }
            g.drawString(font,Component.translatable("item.cbc_gc."+aid.id),x+49,line,0xff453532,false);
            g.drawString(font,String.format(Locale.ROOT,"%02d:%02d",left/60,left%60),x+223,line,0xff34695d,false);
        }
        if(row==0)g.drawString(font,Component.translatable("lab.cbc_gc.empty"),x+33,y+top+13,0xff806854,false);
    }
}
