package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.bio.CbcGcBioSpace;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** One quiet spatial electrical loop per charged, nearby fitting. */
public final class CbcGcUvLampSound extends AbstractTickableSoundInstance {
    private static final java.util.Map<CbcGcUvLampBlockEntity,CbcGcUvLampSound> ACTIVE=new java.util.IdentityHashMap<>();
    private final CbcGcUvLampBlockEntity lamp;
    private CbcGcUvLampSound(CbcGcUvLampBlockEntity lamp) {
        super(CbcGcModSounds.UV_LAMP_HUM.get(),SoundSource.BLOCKS,RandomSource.create());
        this.lamp=lamp;looping=true;delay=0;volume=.22F;pitch=1;position();
    }
    private void position() {
        var p=CbcGcBioSpace.world(lamp.getLevel(),CbcGcUvLampBlock.emitter(lamp.getBlockPos(),lamp.getBlockState()));
        x=p.x;y=p.y;z=p.z;
    }
    private static boolean audible(CbcGcUvLampBlockEntity lamp,long now) {
        var mc=Minecraft.getInstance();
        return mc.player!=null && CbcGcUvLampClient.running(lamp,now)
                && CbcGcBioSpace.world(lamp.getLevel(),net.minecraft.world.phys.Vec3.atCenterOf(lamp.getBlockPos()))
                    .distanceToSqr(CbcGcBioSpace.world(mc.level,mc.player.getEyePosition()))<144;
    }
    public static void update(CbcGcUvLampBlockEntity lamp,long now) {
        if(!audible(lamp,now)){remove(lamp);return;}
        var old=ACTIVE.get(lamp);var manager=Minecraft.getInstance().getSoundManager();
        if(old==null || old.isStopped() || !manager.isActive(old)) {
            remove(lamp);var sound=new CbcGcUvLampSound(lamp);ACTIVE.put(lamp,sound);manager.play(sound);
        }
    }
    public static void remove(CbcGcUvLampBlockEntity lamp) {
        var old=ACTIVE.remove(lamp);if(old!=null){old.stop();Minecraft.getInstance().getSoundManager().stop(old);}
    }
    @Override public void tick() {
        if(!audible(lamp,System.currentTimeMillis())){remove(lamp);return;}
        position();
    }
}
