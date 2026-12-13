package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.network.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Observations only: sound is private to the examiner, reflex interpretation remains manual. */
public final class CbcGcExaminationScreen extends Screen {
    private CbcGcExaminationStatePayload state;
    private final ItemStack instrument;
    private CbcGcStethoscopeSound breathing;
    private int age;
    private final int[] amplitudes=new int[2];
    private final long[] reactionStarted=new long[2];
    private boolean ended;
    private Button accept,print,left,right;
    private int x,y,w,h;
    private CbcGcExaminationScreen(CbcGcExaminationStatePayload state) {
        super(Component.translatable("diagnostic.cbc_gc."+CbcGcDiagnosticReports.kindKey(state.kind())));this.state=state;
        instrument=(state.kind()==0?CbcGcModItems.THERMOMETER:state.kind()==1?CbcGcModItems.STETHOSCOPE:
                CbcGcModItems.REFLEX_HAMMER).get().getDefaultInstance();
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
                screen.breathing.fadeOut();screen.breathing=null;
            }
            if(p.stage()==3 && p.kind()==2 && p.examiner() && p.side()>=0 && p.side()<2) {
                screen.amplitudes[p.side()]=Math.clamp(p.observation(),0,40);
                screen.reactionStarted[p.side()]=net.minecraft.Util.getMillis();
                mc.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.WOOD_HIT,1,.6f));
            }
            screen.state=p;screen.buttons();return;
        }
        if(p.stage()==0 || p.stage()==1)mc.setScreen(new CbcGcExaminationScreen(p));
    }
    private void command(int action){PacketDistributor.sendToServer(new CbcGcExaminationActionPayload(state.session(),action));}
    @Override protected void init() {
        w=280;h=220;x=(width-w)/2;y=(height-h)/2;
        accept=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.accept"),b->command(0))
                .bounds(x+30,y+161,w-60,18).build());
        print=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.print"),b->command(2))
                .bounds(x+30,y+161,w-60,18).build());
        left=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.left"),b->command(3))
                .bounds(x+30,y+140,108,18).build());
        right=addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.right"),b->command(4))
                .bounds(x+142,y+140,108,18).build());
        addRenderableWidget(Button.builder(Component.translatable("diagnostic.cbc_gc.cancel"),b->{command(1);ended=true;onClose();})
                .bounds(x+30,y+182,w-60,18).build());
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
        if(age%20==0 && state.kind()!=0 && state.stage()!=0)command(5);
        if(state.kind()==1 && state.examiner() && state.stage()!=0) {
            if(breathing==null || age%20==0 && !minecraft.getSoundManager().isActive(breathing)) {
                breathing=new CbcGcStethoscopeSound(this,state.observation());
                minecraft.getSoundManager().play(breathing);
            }
        }
    }
    @Override public void removed() {
        if(breathing!=null && minecraft!=null)minecraft.getSoundManager().stop(breathing);
        if(!ended)command(1);
        super.removed();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.blit(CbcGcMedicalCardScreen.BOARD,x,y,0,0,w,h,w,h);
        g.renderItem(instrument,x+20,y+16);
        g.drawCenteredString(font,title,x+w/2,y+20,0xfffcf2d5);
        g.drawString(font,Component.translatable("diagnostic.cbc_gc.patient",state.patient()),x+33,y+46,0xff34323b,false);
        g.drawString(font,Component.translatable("diagnostic.cbc_gc.examiner",state.doctor()),x+33,y+59,0xff32675c,false);
        if(state.stage()!=0 && state.kind()==2 && state.examiner()) {
            leg(g,x+84,y+104,0);leg(g,x+196,y+104,1);
        } else {
            String hint=state.stage()==0?(state.examiner()?"waiting":"consent"):state.examiner()?"listen":"patient_still";
            g.pose().pushPose();g.pose().translate(x+33,y+88,0);g.pose().scale(2.5f,2.5f,1);
            g.renderItem(instrument,0,0);g.pose().popPose();
            int line=y+81;
            for(var part:font.split(Component.translatable("diagnostic.cbc_gc."+hint),168)) {
                g.drawString(font,part,x+81,line,0xff503e36,false);line+=11;
            }
        }
        super.render(g,mx,my,partial);
    }
    private void leg(GuiGraphics g,int cx,int cy,int side) {
        long elapsed=net.minecraft.Util.getMillis()-reactionStarted[side];
        float angle=ReflexMotion.angle(amplitudes[side],elapsed);
        g.fill(cx-23,cy-27,cx+23,cy-7,0xff725035);
        g.fill(cx-22,cy-25,cx+22,cy-10,0xffcb9558);
        g.fill(cx-9,cy-31,cx+9,cy+3,0xff234344);
        g.fill(cx-7,cy-30,cx+6,cy-2,0xff45847a);
        g.fill(cx-7,cy-29,cx-3,cy-6,0xff79ad91);
        g.pose().pushPose();g.pose().translate(cx,cy,0);
        // Both profiles face right: extension moves the toes forward on either side.
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-angle));
        g.fill(-8,-2,8,24,0xff234344);g.fill(-6,1,6,22,0xff49827b);
        g.fill(-6,2,-3,20,0xff76ad94);
        g.fill(-8,20,12,30,0xff493336);g.fill(-6,21,10,26,0xff936047);
        g.fill(-6,21,0,23,0xffc28a55);
        g.fill(-6,-5,6,5,0xffe4c49b);g.fill(-5,-4,5,2,0xffffefc7);
        g.pose().popPose();
        float tap=elapsed>=0 && elapsed<165?1-elapsed/165f:0;
        g.pose().pushPose();g.pose().translate(cx-23+10*tap,cy+7,0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-12+38*tap));
        g.pose().scale(1.35f,1.35f,1);g.renderItem(instrument,-8,-8);
        g.pose().popPose();
    }
}
