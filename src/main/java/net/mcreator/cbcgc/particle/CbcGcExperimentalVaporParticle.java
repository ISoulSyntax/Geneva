package net.mcreator.cbcgc.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.mcreator.cbcgc.particle.fog.CbcGcDecorativeFogParticle;

/** Visual adapter for the existing vapor packet. No server/gameplay parameters are changed. */
public final class CbcGcExperimentalVaporParticle extends CbcGcDecorativeFogParticle {
    public CbcGcExperimentalVaporParticle(ClientLevel level,double x,double y,double z,
                             CbcGcVaporParticleOptions options,SpriteSet sprites,int lifetime) {
        super(level,x,y,z,options.rgb(),options.scale()*3.2F,sprites,lifetime,Style.MIST);
    }
}
