package net.mcreator.cbcgc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Private local loop. Never broadcast, positioned in the world, or audible to the patient. */
final class CbcGcStethoscopeSound extends AbstractTickableSoundInstance {
    private final CbcGcExaminationScreen owner;
    private boolean fading;
    private int gainTicks;

    CbcGcStethoscopeSound(CbcGcExaminationScreen owner,int observation) {
        super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                "cbc_gc","diagnostic_breath_"+(observation&7))),SoundSource.PLAYERS,SoundInstance.createUnseededRandom());
        this.owner=owner;
        looping=true;delay=0;relative=true;attenuation=SoundInstance.Attenuation.NONE;
        volume=0;pitch=1;
    }

    void fadeOut() { fading=true; }

    @Override public boolean canStartSilent() { return true; }

    @Override public void tick() {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || mc.screen!=owner) {
            volume=0;stop();return;
        }
        gainTicks=Math.clamp(gainTicks+(fading?-1:1),0,8);
        volume=.75F*net.mcreator.cbcgc.diagnostic.DiagnosticRules.listeningGain(gainTicks);
        if(fading && gainTicks==0)stop();
    }
}
