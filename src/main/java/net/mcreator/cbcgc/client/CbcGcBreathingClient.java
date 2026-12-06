package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcBreathing;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.mcreator.cbcgc.network.CbcGcBreathingInputPayload;
import net.mcreator.cbcgc.network.CbcGcBreathingStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcBreathingClient {
    private static int session,level,cycle,tick,successes,lastPressedCycle=-1;
    private static boolean running,serverPaused,uiPaused,resolved;
    private static net.minecraft.client.player.LocalPlayer owner;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static SoundInstance wheeze;
    public static boolean active() {
        var mc=Minecraft.getInstance();
        return running && mc.player==owner && mc.level==world && owner!=null && owner.isAlive();
    }
    public static void accept(CbcGcBreathingStatePayload p) {
        if(p.level()<1 || p.level()>5 || p.tick()<0 || p.tick()>=CbcGcBreathing.passUnits(p.level())
                || p.cycle()<0 || p.successes()<0 || p.successes()>12) return;
        if((p.flags()&1)==0) { if(p.session()==session) clear(); return; }
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || !mc.player.isAlive()) return;
        if(session!=p.session() || !active()) {
            clear(); session=p.session(); owner=mc.player; world=mc.level; lastPressedCycle=-1;
            uiPaused=mc.screen!=null || CbcGcSymptomClient.actionsBlocked() || CbcGcVomitingClient.locked();
            PacketDistributor.sendToServer(new CbcGcBreathingInputPayload(session,p.cycle(),uiPaused?1:2));
        }
        running=true; level=p.level(); cycle=p.cycle(); tick=p.tick(); successes=p.successes(); serverPaused=(p.flags()&2)!=0;
        resolved=(p.flags()&4)!=0;
    }
    private static void stopSound() {
        if(wheeze!=null) Minecraft.getInstance().getSoundManager().stop(wheeze);
        wheeze=null;
    }
    private static void clear() { running=false; stopSound(); owner=null; world=null; }
    private static boolean paused() {return uiPaused || serverPaused;}
    private static void press() {
        if(!active() || paused() || resolved || lastPressedCycle==cycle) return;
        lastPressedCycle=cycle;
        PacketDistributor.sendToServer(new CbcGcBreathingInputPayload(session,cycle,0));
    }
    @SubscribeEvent public static void key(InputEvent.Key event) {
        var mc=Minecraft.getInstance();
        if(event.getAction()==GLFW.GLFW_PRESS && mc.screen==null && mc.options.keyJump.matches(event.getKey(),event.getScanCode())) press();
    }
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre event) {
        var mc=Minecraft.getInstance();
        if(active() && mc.screen==null && mc.options.keyJump.matchesMouse(event.getButton())) {
            if(event.getAction()==GLFW.GLFW_PRESS) press();
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if(active()) {
            event.getInput().jumping=false;
            var mc=Minecraft.getInstance();
            mc.player.setSprinting(false); mc.options.keySprint.setDown(false);
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!active()) { if(running) clear(); return; }
        var mc=Minecraft.getInstance();
        mc.player.setSprinting(false); mc.options.keySprint.setDown(false);
        boolean shouldPause=mc.screen!=null || CbcGcSymptomClient.actionsBlocked() || CbcGcVomitingClient.locked() || mc.player.isSleeping();
        if(shouldPause!=uiPaused) {
            uiPaused=shouldPause;
            PacketDistributor.sendToServer(new CbcGcBreathingInputPayload(session,cycle,uiPaused?1:2));
        }
        if(paused() || mc.isPaused()) { stopSound(); return; }
        tick+=CbcGcBreathing.STEP_UNITS; // prediction only; no reset on input
        if(tick>=CbcGcBreathing.passUnits(level)) {
            tick-=CbcGcBreathing.passUnits(level); cycle++; resolved=false;
        }
        if(wheeze==null || !mc.getSoundManager().isActive(wheeze)) {
            wheeze=SimpleSoundInstance.forUI(CbcGcModSounds.SYMPTOM_BREATHING.get(),1,0.6F);
            mc.getSoundManager().play(wheeze);
        }
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        if(!active()) return;
        var mc=Minecraft.getInstance(); var g=event.getGuiGraphics();
        int width=182,height=9,x=(g.guiWidth()-width)/2,y=g.guiHeight()-53;
        g.fill(x-2,y-2,x+width+2,y+height+2,0xCC101018);
        g.fill(x,y,x+width,y+height,0xFFAD493A);
        int left=(int)Math.round(width*(.5-CbcGcBreathing.zone(level)/2));
        int right=(int)Math.round(width*(.5+CbcGcBreathing.zone(level)/2));
        g.fill(x+left,y,x+right,y+height,0xFF45AB62);
        double partial=paused() || mc.isPaused()?0:event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int runner=x+(int)Math.round((width-1)*CbcGcBreathing.position(level,cycle,tick+CbcGcBreathing.STEP_UNITS*partial));
        g.fill(runner-1,y-2,runner+2,y+height+2,0xFFFFFFFF);
        var text=Component.translatable(paused()?"screen.cbc_gc.breathing.paused":"screen.cbc_gc.breathing.progress",
                successes,CbcGcBreathing.required(level),mc.options.keyJump.getTranslatedKeyMessage());
        g.drawCenteredString(mc.font,text,g.guiWidth()/2,y-12,0xFFFFFFFF);
    }
    private CbcGcBreathingClient() { }
}
