package net.mcreator.cbcgc.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static net.mcreator.cbcgc.client.CbcGcFlameEffectProfiles.Mode;

/** Transparent non-pausing screen: the preview uses the actual world/pack pipeline. */
public final class CbcGcFlameTestScreen extends Screen {
    private final String profile;
    private Mode mode=Mode.CUSTOM;
    private boolean saveFailed;
    private int ticks;
    private Button confirm;
    public CbcGcFlameTestScreen(String profile) { super(Component.translatable("screen.cbc_gc.flame_test.title")); this.profile=profile; }
    public Mode mode() { return mode; }
    public String profile() { return profile; }
    @Override protected void init() {
        int gap=4,w=Math.min(142,(width-24)/3),x=(width-(w*3+gap*2))/2,y=height-83;
        addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.flame_test.custom"),b->select(Mode.CUSTOM)).bounds(x,y,w,20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.flame_test.no_heat"),b->select(Mode.CUSTOM_NO_HEAT)).bounds(x+w+gap,y,w,20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.flame_test.vanilla"),b->select(Mode.VANILLA)).bounds(x+(w+gap)*2,y,w,20).build());
        int large=Math.min(270,width-24);
        confirm=addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.flame_test.confirm"),b->{
            if(CbcGcFlameTest.confirm(profile,mode)) onClose(); else saveFailed=true;
        }).bounds((width-large)/2,height-58,large,20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.cbc_gc.flame_test.later"),b->onClose())
                .bounds((width-large)/2,height-33,large,20).build());
        confirm.active=ticks>=40;
    }
    private void select(Mode selected) { mode=selected; ticks=0; confirm.active=false; saveFailed=false; }
    @Override public void tick() {
        ticks++; confirm.active=ticks>=40;
        if(minecraft==null || minecraft.player==null || !minecraft.player.isAlive()) onClose();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partial) { /* Do not blur/dim the scene. */ }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial) {
        graphics.fill(0,0,width,65,0xBD11161C);
        graphics.fill(0,height-108,width,height,0xE011161C);
        graphics.drawCenteredString(font,title,width/2,9,0xFFFFFF);
        graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.flame_test.drag"),width/2,25,0xCFD6DD);
        graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.flame_test.safe"),width/2,39,0x8BE0AE);
        String modeKey=mode==Mode.CUSTOM ? "custom" : mode==Mode.CUSTOM_NO_HEAT ? "no_heat" : "vanilla";
        graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.flame_test.mode",Component.translatable("screen.cbc_gc.flame_test."+modeKey)),width/2,height-102,0xFFD47A);
        if(saveFailed) graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.flame_test.save_failed"),width/2,53,0xFF7777);
        else if(CbcGcFlameHeat.failed() && mode==Mode.CUSTOM)
            graphics.drawCenteredString(font,Component.translatable("screen.cbc_gc.flame_test.heat_failed"),width/2,53,0xFFAA77);
        else graphics.drawCenteredString(font,font.plainSubstrByWidth(profile,width-16),width/2,53,0x8FA3B5);
        super.render(graphics,mouseX,mouseY,partial);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if(button==0 && y>65 && y<height-108 && minecraft!=null && minecraft.player!=null) {
            minecraft.player.setYRot(minecraft.player.getYRot()+(float)dx*.3F);
            minecraft.player.setXRot(net.minecraft.util.Mth.clamp(minecraft.player.getXRot()+(float)dy*.3F,-85F,85F));
            return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public void onClose() {
        CbcGcFlameClient.clearPreview();
        super.onClose();
    }
}
