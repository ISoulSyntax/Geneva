package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcOrganEffectRules;
import net.mcreator.cbcgc.client.ui.UiOrganInertia;
import net.mcreator.cbcgc.network.CbcGcOrganStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.glfw.GLFW;

/** Own-player presentation. Native cursor inertia is restricted to the active, hovered game window. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcOrganClient {
    private static LocalPlayer owner;
    private static ClientLevel world;
    private static int respiratory,nervous,restTicks,recoveryDelay;
    private static double stamina=1,frameSeconds=.016,x,y,targetX,targetY,nativeX,nativeY,warpX,warpY;
    private static boolean locked,virtual,warpPending;
    private static long lastFrame;
    private static Screen screen;
    private static final UiOrganInertia TURN_X=new UiOrganInertia(),TURN_Y=new UiOrganInertia(),
            GUI_X=new UiOrganInertia(),GUI_Y=new UiOrganInertia();
    public static void accept(CbcGcOrganStatePayload state) {
        var mc=Minecraft.getInstance();if(mc.player==null || mc.level==null)return;
        if(owner!=mc.player || world!=mc.level)reset();
        owner=mc.player;world=mc.level;
        respiratory=Math.max(0,Math.min(3,state.respiratory()));nervous=Math.max(0,Math.min(3,state.nervous()));
        stamina=Double.isFinite(state.stamina())?Math.max(0,Math.min(1,state.stamina())):1;
        locked=state.locked();recoveryDelay=Math.max(0,Math.min(10,state.delayTicks()));restTicks=0;
    }
    private static boolean valid() {
        var mc=Minecraft.getInstance();return owner!=null && owner==mc.player && world==mc.level && owner.isAlive() && restTicks<60;
    }
    private static boolean inertiaAllowed() {
        return valid() && nervous>0 && !CbcGcSymptomClient.actionsBlocked()
                && !CbcGcSymptomClient.active("coordination_loss");
    }
    private static boolean guiAllowed() {
        var mc=Minecraft.getInstance();return inertiaAllowed() && mc.isWindowActive() && mc.getOverlay()==null
                && GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_HOVERED)==GLFW.GLFW_TRUE
                && mc.screen!=null && !(mc.screen instanceof ChatScreen) && !(mc.screen instanceof PauseScreen)
                && !(mc.screen instanceof DeathScreen);
    }
    private static void reset() {
        owner=null;world=null;respiratory=0;nervous=0;stamina=1;locked=false;recoveryDelay=0;warpPending=false;
        virtual=false;screen=null;lastFrame=0;TURN_X.reset();TURN_Y.reset();GUI_X.reset();GUI_Y.reset();
    }
    /** Called once per mouse frame, including frames without physical mouse movement. */
    public static double[] mouseFrame(double rawX,double rawY) {
        long now=System.nanoTime();frameSeconds=lastFrame==0?.016:Math.max(0,Math.min(.1,(now-lastFrame)/1e9));lastFrame=now;
        var mc=Minecraft.getInstance();
        if(!valid()){reset();return null;}
        boolean enabled=guiAllowed() && rawX>=0 && rawY>=0
                && rawX<mc.getWindow().getScreenWidth() && rawY<mc.getWindow().getScreenHeight();
        if(mc.screen!=screen) {
            GUI_X.reset();GUI_Y.reset();TURN_X.reset();TURN_Y.reset();
            screen=mc.screen;virtual=false;x=rawX;y=rawY;
        }
        if(!enabled) {
            GUI_X.reset();GUI_Y.reset();virtual=false;warpPending=false;x=rawX;y=rawY;
            if(!inertiaAllowed() || !mc.isWindowActive()){TURN_X.reset();TURN_Y.reset();}
            return null;
        }
        if(!virtual){x=targetX=nativeX=rawX;y=targetY=nativeY=rawY;virtual=true;return new double[]{0,0};}
        double oldX=x,oldY=y,t=CbcGcOrganEffectRules.inertiaSeconds(nervous);
        x+=GUI_X.step(targetX-x-GUI_X.pending(),frameSeconds,t);
        y+=GUI_Y.step(targetY-y-GUI_Y.pending(),frameSeconds,t);
        x=Math.max(0,Math.min(mc.getWindow().getScreenWidth()-1,x));y=Math.max(0,Math.min(mc.getWindow().getScreenHeight()-1,y));
        if(Math.abs(x-rawX)+Math.abs(y-rawY)>.01 && guiAllowed()) {
            warpX=nativeX=x;warpY=nativeY=y;warpPending=true;
            GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),x,y);
        }
        return new double[]{x-oldX,y-oldY};
    }
    /** Suppress feedback from our own window-local warp, but preserve genuine physical mouse deltas. */
    public static boolean nativeMove(double px,double py) {
        if(!virtual || !guiAllowed())return false;
        if(warpPending && Math.abs(px-warpX)<.01 && Math.abs(py-warpY)<.01){warpPending=false;nativeX=px;nativeY=py;return true;}
        var window=Minecraft.getInstance().getWindow();
        if(px<0 || py<0 || px>=window.getScreenWidth() || py>=window.getScreenHeight()){virtual=false;warpPending=false;return false;}
        targetX=Math.max(0,Math.min(window.getScreenWidth()-1,targetX+px-nativeX));
        targetY=Math.max(0,Math.min(window.getScreenHeight()-1,targetY+py-nativeY));
        nativeX=px;nativeY=py;return false;
    }
    public static boolean virtual(){return virtual && guiAllowed();}
    public static double mouseX(double raw){return virtual()?x:raw;}
    public static double mouseY(double raw){return virtual()?y:raw;}
    public static double[] turn(double dx,double dy) {
        if(!inertiaAllowed() || !Minecraft.getInstance().isWindowActive()){
            TURN_X.reset();TURN_Y.reset();return new double[]{dx,dy};
        }
        double settle=CbcGcOrganEffectRules.inertiaSeconds(nervous);
        return new double[]{TURN_X.step(dx,frameSeconds,settle),TURN_Y.step(dy,frameSeconds,settle)};
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(!valid()){reset();return;}
        if(!mc.isPaused()) {
            restTicks++;
            var next=CbcGcOrganEffectRules.stamina(stamina,locked,recoveryDelay,respiratory,
                    mc.player.isSprinting() && !mc.player.isPassenger() && !mc.player.getAbilities().flying,
                    mc.player.getDeltaMovement().horizontalDistanceSqr()>1e-6,false,1);
            stamina=next.value();locked=next.locked();recoveryDelay=next.delayTicks();
        }
        if(locked){mc.player.setSprinting(false);mc.options.keySprint.setDown(false);}
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();if(!valid() || respiratory==0 || mc.options.hideGui)return;
        var g=event.getGuiGraphics();int left=g.guiWidth()/2-91,top=g.guiHeight()-65;
        g.fill(left,top,left+182,top+5,0xCC101722);
        g.fill(left,top,left+(int)(182*stamina),top+5,locked?0xFFEBAD62:0xFF53D8EA);
        g.drawString(mc.font,Component.translatable(locked?"debug.cbc_gc.progression.stamina_locked":"debug.cbc_gc.progression.stamina",
                        Math.round(100*CbcGcOrganEffectRules.unlockAt(respiratory))),
                left,top-10,0xFFFFFFFF,false);
    }
    @SubscribeEvent public static void jump(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent event) {
        if(!valid() || event.getEntity()!=owner)return;
        var next=CbcGcOrganEffectRules.stamina(stamina,locked,recoveryDelay,respiratory,false,false,true,0);
        stamina=next.value();locked=next.locked();recoveryDelay=next.delayTicks();
    }
    private CbcGcOrganClient() {}
}
