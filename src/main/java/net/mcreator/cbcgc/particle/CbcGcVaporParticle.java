package net.mcreator.cbcgc.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Original small rising gas particles, restored as the default visual. */
public class CbcGcVaporParticle extends TextureSheetParticle {
    private static final float START_ALPHA=0.28F;
    private static final float GROWTH_RATIO=0.006F/0.28F;
    private static final double RISE_SPEED=0.022D,DRIFT=0.006D;
    private final float baseScale;

    public CbcGcVaporParticle(ClientLevel level,double x,double y,double z,
                              CbcGcVaporParticleOptions options,SpriteSet sprites) {
        super(level,x,y,z,0,0,0);
        lifetime=40+level.random.nextInt(40);
        gravity=0;friction=.94F;
        xd=(level.random.nextDouble()-.5D)*DRIFT;
        zd=(level.random.nextDouble()-.5D)*DRIFT;
        yd=RISE_SPEED;
        baseScale=options.scale();
        quadSize=baseScale*(.7F+level.random.nextFloat()*.6F);
        setColor(1F,1F,1F);setAlpha(START_ALPHA);
        setSprite(sprites.get(CbcGcVaporPalette.nearest(options.rgb()),CbcGcVaporPalette.size()-1));
    }
    @Override public void tick() {
        super.tick();
        yd=RISE_SPEED;
        quadSize+=baseScale*GROWTH_RATIO;
        setAlpha(START_ALPHA*(1F-(float)age/lifetime));
    }
    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
