package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Петля механизма существует только пока реально идёт рабочий тик станка. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcBioWorkbenchSound extends AbstractTickableSoundInstance {
    private static final java.util.Map<CbcGcBioWorkbenchBlockEntity,CbcGcBioWorkbenchSound> ACTIVE = new java.util.HashMap<>();
    private final CbcGcBioWorkbenchBlockEntity workbench;

    private CbcGcBioWorkbenchSound(CbcGcBioWorkbenchBlockEntity workbench) {
        super(CbcGcModSounds.BIO_WORKBENCH_CRAFTING.get(),SoundSource.BLOCKS,RandomSource.create());
        this.workbench=workbench;
        looping=true;
        delay=0;
        // The asset is loudness-matched to Create's cogs. An isolated cog ambience uses
        // 1.5 * 0.025 * 2 = 0.075 at the source, with the same 16-block linear falloff.
        volume=.0975F; // +30% over the previous calibrated level (0.075).
        pitch=1;
        x=workbench.getBlockPos().getX()+.5;
        y=workbench.getBlockPos().getY()+.5;
        z=workbench.getBlockPos().getZ()+.5;
    }

    public static void update(CbcGcBioWorkbenchBlockEntity be) {
        var old=ACTIVE.get(be);
        if (!running(be)) {
            if(old!=null) old.cancel();
        } else if(old==null || old.isStopped()) {
            var sound=new CbcGcBioWorkbenchSound(be);
            ACTIVE.put(be,sound);
            Minecraft.getInstance().getSoundManager().play(sound);
        }
    }

    private static boolean running(CbcGcBioWorkbenchBlockEntity be) {
        return !be.isRemoved() && be.getLevel()!=null && be.getLevel()==Minecraft.getInstance().level
                && be.isCrafting() && be.getSpeed()!=0;
    }

    private void cancel() {
        stop();
        ACTIVE.remove(workbench,this);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        for(var sound : java.util.List.copyOf(ACTIVE.values())) {
            if(sound.workbench.getLevel()==event.getLevel()) sound.cancel();
        }
    }

    @Override
    public void tick() {
        if(!running(workbench)) cancel();
    }
}
