package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.mcreator.cbcgc.network.CbcGcSymptomActivePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Transient attacks use remaining online ticks, never wall time or cross-dimension game time. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcSensorySymptoms {
    public static final String COUGH_TICKS="cbc_gc_cough_ticks";

    /** Compensate vanilla's cubic mouse transfer curve to scale actual turning, even at sensitivity zero. */
    public static double headacheSensitivity(double original,int level) {
        double factor=level==4?.3:level==5?.2:1;
        if(factor==1) return original;
        return (Math.cbrt(factor)*(original*0.6F+0.2F)-0.2F)/0.6F;
    }

    public static int durationTicks(String id,int level) {
        if(level<1 || level>5) return 0;
        return switch(id) {
            case "cough" -> (level+1)*20;
            case "headache" -> (level+1)*40;
            case "dizziness" -> (2+2*level)*20;
            case "chills" -> (2+2*level)*40;
            case "coordination_loss" -> (2+2*level)*30;
            case "tinnitus" -> (level>=3?5*level-5:level+1)*20;
            case "confusion" -> (45+15*level)*20;
            case "paralysis" -> (6+2*level)*20;
            default -> 0;
        };
    }

    public static double hearingGain(int level) { return level<3?1:level==3?.55:level==4?.25:0; }

    public static final float DIZZINESS_STRENGTH=6F;

    public static void start(LivingEntity entity,String id,int level) {
        int ticks=durationTicks(id,level);
        if(entity.level().isClientSide || ticks==0 || !entity.isAlive()) return;
        if(id.equals("chills"))
            CbcGcSimpleSymptoms.addEffect(entity,net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,ticks,level>=4?1:0);
        if(id.equals("cough")) {
            entity.getPersistentData().putInt(COUGH_TICKS,ticks);
            entity.setSprinting(false);
            coughSound(entity,CoughCue.FIRST);
        }
        if(entity instanceof ServerPlayer player)
            PacketDistributor.sendToPlayer(player,new CbcGcSymptomActivePayload(id,level,ticks));
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide) return;
        int remaining=entity.getPersistentData().getInt(COUGH_TICKS);
        if(remaining<=0) return;
        if(entity.isAlive()) entity.setSprinting(false);
        if(!entity.isAlive() || remaining==1) entity.getPersistentData().remove(COUGH_TICKS);
        else {
            entity.getPersistentData().putInt(COUGH_TICKS,remaining-1);
            var cue=coughFollowUp(remaining-1);
            if(cue!=null)coughSound(entity,cue);
        }
    }

    public enum CoughCue {
        FIRST(CbcGcModSounds.COUGH_FIRST,1,1),
        PAIR(CbcGcModSounds.SYMPTOM_COUGH,.94f,1.04f),
        SINGLE(CbcGcModSounds.COUGH_LAST,.83f,.96f),
        END(CbcGcModSounds.SYMPTOM_COUGH,.76f,.95f);

        public final java.util.function.Supplier<net.minecraft.sounds.SoundEvent> sound;
        public final float volume,pitch;
        CoughCue(java.util.function.Supplier<net.minecraft.sounds.SoundEvent> sound,float volume,float pitch) {
            this.sound=sound;this.volume=volume;this.pitch=pitch;
        }
    }

    // Both listeners use the same remaining-tick clock. Each clip finishes before the next cue.
    public static CoughCue coughFollowUp(int remaining) {
        return switch(remaining) {
            case 105 -> CoughCue.PAIR;
            case 63 -> CoughCue.SINGLE;
            case 25 -> CoughCue.END;
            default -> null;
        };
    }

    private static void coughSound(LivingEntity entity,CoughCue cue) {
        entity.level().playSound(entity instanceof ServerPlayer player?player:null,
                entity.getX(),entity.getY(),entity.getZ(),
                cue.sound.get(),net.minecraft.sounds.SoundSource.PLAYERS,cue.volume,cue.pitch);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { clear(event); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { clear(event); }
    private static void clear(PlayerEvent event) {
        event.getEntity().getPersistentData().remove(COUGH_TICKS);
    }
    private CbcGcSensorySymptoms() { }
}
