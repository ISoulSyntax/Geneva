package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcSensorySymptoms;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.mcreator.cbcgc.network.CbcGcSymptomActivePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Additive camera angles and temporary input scaling; never writes user options or player rotation. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcSymptomClient {
    private static final ResourceLocation FROST=ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");
    private static final java.util.Map<String,Attack> ACTIVE=new java.util.HashMap<>();
    private static final class Attack {
        final int level,total;
        final net.minecraft.client.player.LocalPlayer owner;
        final net.minecraft.client.multiplayer.ClientLevel world;
        int remaining;
        float yaw,pitch;
        SoundInstance sound;
        Attack(int level,int ticks) {
            this.level=level; total=ticks; remaining=ticks;
            owner=Minecraft.getInstance().player; world=Minecraft.getInstance().level;
            yaw=owner.getYRot(); pitch=owner.getXRot();
        }
    }

    public static void accept(CbcGcSymptomActivePayload payload) {
        if((payload.symptom().equals("headache") || payload.symptom().equals("cough"))
                && payload.level()==0 && payload.ticks()==0) {
            var old=ACTIVE.remove(payload.symptom());
            if(old!=null)stop(old);
            return;
        }
        if(!java.util.Set.of("cough","headache","dizziness","chills","tinnitus","coordination_loss","confusion","paralysis","neurological_syndrome").contains(payload.symptom())
                || payload.level()<1 || payload.level()>5 || payload.ticks()<1 || payload.ticks()>2400) return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || !mc.player.isAlive()) return;
        var old=ACTIVE.remove(payload.symptom());
        if(old!=null) stop(old);
        var attack=new Attack(payload.level(),payload.ticks());
        if(payload.symptom().equals("paralysis")) { attack.yaw=payload.yaw(); attack.pitch=payload.pitch(); }
        ACTIVE.put(payload.symptom(),attack);
        play(payload.symptom(),attack);
        refreshGain();
    }

    private static boolean valid(Attack a) {
        var mc=Minecraft.getInstance();
        return a!=null && a.remaining>0 && mc.player==a.owner && mc.level==a.world && a.owner.isAlive();
    }
    private static void stop(Attack a) {
        if(a.sound!=null) Minecraft.getInstance().getSoundManager().stop(a.sound);
    }
    private static void play(String id,Attack a) {
        if(id.equals("cough")) {
            var cue=a.total==a.remaining?CbcGcSensorySymptoms.CoughCue.FIRST:CbcGcSensorySymptoms.coughFollowUp(a.remaining);
            if(cue!=null) {
                a.sound=SimpleSoundInstance.forUI(cue.sound.get(),cue.pitch,cue.volume);
                Minecraft.getInstance().getSoundManager().play(a.sound);
            }
            return;
        }
        SoundEvent sound=switch(id) {
            case "headache" -> CbcGcModSounds.SYMPTOM_HEADACHE.get();
            case "chills" -> CbcGcModSounds.SYMPTOM_CHILLS.get();
            case "tinnitus" -> CbcGcModSounds.SYMPTOM_TINNITUS.get();
            default -> null;
        };
        if(sound!=null) {
            stop(a);
            a.sound=SimpleSoundInstance.forUI(sound,1.0F,1.0F);
            Minecraft.getInstance().getSoundManager().play(a.sound);
        }
    }

    public static boolean active(String id) { return valid(ACTIVE.get(id)); }
    public static boolean paralyzed() { return active("paralysis"); }
    public static boolean actionsBlocked() { return paralyzed() || CbcGcAnimatedSymptomClient.locked(); }
    public static boolean leftBlocked() { return actionsBlocked() || active("confusion"); }
    public static float hearingGain() {
        var a=ACTIVE.get("tinnitus");
        return valid(a)?(float)net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.hearingGain(a.level):1;
    }
    private static void refreshGain() {
        var mc=Minecraft.getInstance();
        mc.getSoundManager().updateSourceVolume(net.minecraft.sounds.SoundSource.MASTER,
                mc.options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.MASTER));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        var iterator=ACTIVE.entrySet().iterator();
        while(iterator.hasNext()) {
            var entry=iterator.next(); var a=entry.getValue();
            if(!valid(a)) { stop(a); iterator.remove(); continue; }
            if(mc.isPaused()) continue;
            if(entry.getKey().equals("cough")) {
                mc.player.setSprinting(false);
                mc.options.keySprint.setDown(false);
            }
            if(--a.remaining==0) { stop(a); iterator.remove(); continue; }
            int elapsed=a.total-a.remaining;
            if(entry.getKey().equals("tinnitus") && elapsed>=(a.level+1)*20) stop(a);
            if(entry.getKey().equals("cough")
                    || entry.getKey().equals("chills") && elapsed%68==0
                    || entry.getKey().equals("headache") && elapsed%30==0) play(entry.getKey(),a);
        }
        refreshGain();
        var paralysis=ACTIVE.get("paralysis");
        if(valid(paralysis)) {
            mc.player.setYRot(paralysis.yaw); mc.player.setXRot(paralysis.pitch);
            mc.player.yRotO=paralysis.yaw; mc.player.xRotO=paralysis.pitch;
        }
    }

    @SubscribeEvent public static void sensitivity(CalculatePlayerTurnEvent event) {
        if(actionsBlocked()) { event.setMouseSensitivity(-0.2F/0.6F); return; }
        var a=ACTIVE.get("headache");
        if(valid(a) && a.level>=4)
            event.setMouseSensitivity(net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.headacheSensitivity(event.getMouseSensitivity(),a.level));
    }

    private static float envelope(Attack a,double partial) {
        return (float)Math.max(0,Math.min(1,Math.min((a.total-a.remaining+partial)/10.0,(a.remaining-partial)/10.0)));
    }
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var mc=Minecraft.getInstance();
        var paralysis=ACTIVE.get("paralysis");
        if(valid(paralysis)) {
            boolean mirrored=mc.options.getCameraType().isMirrored();
            event.setYaw(paralysis.yaw+(mirrored?180:0)); event.setPitch(paralysis.pitch*(mirrored?-1:1)); event.setRoll(0);
            return;
        }
        if(mc.isPaused()) return;
        for(var entry:ACTIVE.entrySet()) {
            var a=entry.getValue();
            if(!valid(a)) continue;
            double time=a.total-a.remaining+event.getPartialTick();
            float fade=envelope(a,event.getPartialTick());
            if(entry.getKey().equals("dizziness")) {
                // Alternating clockwise/counterclockwise roll and gentle left/right drift.
                float strength=net.mcreator.cbcgc.bio.CbcGcSensorySymptoms.DIZZINESS_STRENGTH;
                event.setRoll(event.getRoll()+(float)Math.sin(time*.075)*(1+a.level*.5F)*fade*strength);
                event.setYaw(event.getYaw()+(float)Math.sin(time*.05)*(.3F+a.level*.15F)*fade*strength);
                event.setPitch(event.getPitch()+(float)Math.sin(time*.06)*.4F*fade*strength);
            } else if(entry.getKey().equals("chills")) {
                event.setRoll(event.getRoll()+(float)Math.sin(time*1.7)*.18F*fade);
                event.setPitch(event.getPitch()+(float)Math.sin(time*2.3)*.12F*fade);
            } else if(entry.getKey().equals("neurological_syndrome")) {
                float strength=1.5F+a.level*.4F;
                event.setRoll(event.getRoll()+(float)Math.sin(time*1.8)*strength*fade);
                event.setPitch(event.getPitch()+(float)Math.sin(time*2.5)*strength*.6F*fade);
                event.setYaw(event.getYaw()+(float)Math.sin(time*2.1)*strength*.5F*fade);
            }
        }
    }

    @SubscribeEvent public static void overlay(RenderGuiEvent.Post event) {
        var a=ACTIVE.get("chills");
        if(!valid(a)) return;
        var graphics=event.getGuiGraphics();
        float opacity=.35F*envelope(a,0);
        RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor(1,1,1,opacity);
        try {
            graphics.blit(FROST,0,0,-90,0,0,graphics.guiWidth(),graphics.guiHeight(),graphics.guiWidth(),graphics.guiHeight());
        } finally {
            graphics.setColor(1,1,1,1);
            RenderSystem.disableBlend(); RenderSystem.depthMask(true); RenderSystem.enableDepthTest();
        }
    }
    private CbcGcSymptomClient() { }
}
