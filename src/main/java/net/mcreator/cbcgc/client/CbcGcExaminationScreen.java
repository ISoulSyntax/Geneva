package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Observations only: sound is private to the examiner, reflex interpretation remains manual. */
public final class CbcGcExaminationScreen extends Screen {
    private CbcGcExaminationStatePayload state;
    private SoundInstance breathing;
    private int age,observedAmplitude,observedSide;
    private long reactionStarted;
    private boolean ended;
    private Button accept,print,left,right;
    private int x,y,w,h;
    private CbcGcExaminationScreen(CbcGcExaminationStatePayload state) {
        super(Component.translatable("diagnostic.cbc_gc."+CbcGcDiagnosticReports.kindKey(state.kind())));this.state=state;
    }
    public static void accept(CbcGcExaminationStatePayload p) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || !DiagnosticRules.validKind(p.kind()) || p.stage()<0 || p.stage()>4)return;
        if(p.stage()==2) {
            if(mc.screen instanceof CbcGcExaminationScreen screen && screen.state.session().equals(p.session())) {
                screen.ended=true;mc.setScreen(null);
            }
            return;
        }
        if(p.kind()==0 && p.stage()!=0)return; // Thermometer has only consent, never a measurement panel.
        if(mc.screen instanceof CbcGcExaminationScreen screen && screen.state.session().equals(p.session())) {
            if(p.kind()==1 && p.observation()!=screen.state.observation() && screen.breathing!=null) {
                mc.getSoundManager().stop(screen.breathing);screen.breathing=null;
            }
            if(p.stage()==3) {
                screen.observedAmplitude=Math.max(0,Math.min(40,p.observation()));screen.observedSide=p.side();
                screen.reactionStarted=net.minecraft.Util.getMillis();
                mc.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.WOOD_HIT,1,.6f));
            }
            screen.state=p;screen.buttons();return;
        }
        if(p.stage()==0 || p.stage()==1)mc.setScreen(new CbcGcExaminationScreen(p));
    }
    private void command(int action){PacketDistributor.sendToServer(new CbcGcExaminationActionPayload(state.session(),action));}
    @Override protected void init() {
        w=Math.min(340,width-12);h=Math.min(228,height-12);x=(width-w)/2;y=(height-h)/2;
        accept=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.accept"),b->command(0))
                .bounds(x+10,y+h-47,w-20,18).build());
        print=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.print"),b->command(2))
                .bounds(x+10,y+h-47,w-20,18).build());
        left=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.left"),b->command(3))
                .bounds(x+10,y+h-70,(w-25)/2,18).build());
        right=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.right"),b->command(4))
                .bounds(x+15+(w-25)/2,y+h-70,(w-25)/2,18).build());
        addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.cancel"),b->{command(1);ended=true;onClose();})
                .bounds(x+10,y+h-24,w-20,18).build());
        buttons();
    }
    private void buttons() {
        if(accept==null)return;
        boolean pending=state.stage()==0;
        accept.visible=pending && !state.examiner();
        print.visible=!pending && state.examiner() && state.kind()!=0;
        left.visible=right.visible=!pending && state.examiner() && state.kind()==2;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partial) {
        // Screen.render invokes this after our custom panel has already been drawn.
        // The default blur would blur the panel and text, leaving only vanilla widgets sharp.
    }
    @Override public void tick() {
        age++;
        if(age%20==0 && state.kind()!=0)command(5);
        if(state.kind()==1 && state.examiner() && state.stage()!=0) {
            if(breathing==null || !minecraft.getSoundManager().isActive(breathing)) {
                var sound=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("cbc_gc","diagnostic_breath_"+(state.observation()&7)));
                breathing=SimpleSoundInstance.forUI(sound,1,.75f);minecraft.getSoundManager().play(breathing);
            }
        }
    }
    @Override public void onClose() {
        if(!ended)command(1);
        super.onClose();
    }
    @Override public void removed() {
        if(breathing!=null && minecraft!=null)minecraft.getSoundManager().stop(breathing);
        if(!ended)command(1);
        super.removed();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fill(x,y,x+w,y+h,0xf0182329);g.fill(x,y,x+w,y+2,0xff55c5bb);
        g.drawCenteredString(font,title,x+w/2,y+9,0xffe6e5dc);
        g.drawWordWrap(font,Component.translatable("diagnostic.cbc_gc.patient",state.patient()),x+10,y+29,w-20,0xffe6e5dc);
        g.drawWordWrap(font,Component.translatable("diagnostic.cbc_gc.examiner",state.doctor()),x+10,y+43,w-20,0xffa4bbb9);
        if(state.stage()==0)
            g.drawWordWrap(font,Component.translatable(state.examiner()?"diagnostic.cbc_gc.waiting":"diagnostic.cbc_gc.consent"),x+10,y+68,w-20,0xffe1c58a);
        else if(state.kind()==1)
            g.drawWordWrap(font,Component.translatable(state.examiner()?"diagnostic.cbc_gc.listen":"diagnostic.cbc_gc.patient_still"),x+10,y+70,w-20,0xffe1c58a);
        else if(state.examiner()) {
            leg(g,x+w/2-45,y+105,0);leg(g,x+w/2+45,y+105,1);
        } else g.drawWordWrap(font,Component.translatable("diagnostic.cbc_gc.patient_still"),x+10,y+70,w-20,0xffe1c58a);
        super.render(g,mx,my,partial);
    }
    private void leg(GuiGraphics g,int cx,int cy,int side) {
        double t=(net.minecraft.Util.getMillis()-reactionStarted)/700.0;
        float angle=side==observedSide && t>=0 && t<1?(float)(Math.sin(t*Math.PI)*observedAmplitude):0;
        g.fill(cx-6,cy-33,cx+6,cy,0xffbecac5);
        g.pose().pushPose();g.pose().translate(cx,cy,0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((side==0?-1:1)*angle));
        g.fill(-5,0,5,24,0xff92aca8);g.fill(-5,21,14,27,0xffbecac5);
        g.pose().popPose();
    }
}
