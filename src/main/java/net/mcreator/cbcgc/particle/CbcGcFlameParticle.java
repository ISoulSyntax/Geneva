package net.mcreator.cbcgc.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.Mth;

/** Собственные анимированные слои: горячее ядро, рваные языки, сажа, капли/искры. */
public final class CbcGcFlameParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final int kind;
    private final float base;
    public void streamPosition(double along) {
        if(kind<2) lifetime=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.flameLifetime(along,kind==0);
    }
    public CbcGcFlameParticle(ClientLevel level,double x,double y,double z,double dx,double dy,double dz,SpriteSet sprites,int kind) {
        super(level,x,y,z,dx,dy,dz);
        this.sprites=sprites; this.kind=kind;
        xd=dx; yd=dy; zd=dz;
        lifetime=kind==2 ? 18+random.nextInt(9) : kind==3 ? 12+random.nextInt(9) : 8+random.nextInt(8);
        base=(kind==0 ? .28F : kind==1 ? .44F : kind==2 ? .25F : .065F)
                *net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.SIZE_MULTIPLIER;
        quadSize=base*(.75F+random.nextFloat()*.5F);
        friction=kind==3 ? .96F : .89F;
        gravity=kind==3 ? .45F : -.035F;
        hasPhysics=true;
        roll=random.nextFloat()*Mth.TWO_PI; oRoll=roll;
        setSpriteFromAge(sprites);
        colors(0);
    }
    private void colors(float age) {
        if(kind==2) { setColor(.20F,.19F,.18F); setAlpha(.20F*(1-age)); }
        else {
            setColor(1,kind==0 ? 1-age*.28F : .82F-age*.32F,kind==0 ? .75F*(1-age) : .16F*(1-age));
            setAlpha(Math.min(1,(1-age)*3)*.98F);
        }
    }
    @Override public void tick() {
        super.tick();
        float f=age/(float)lifetime;
        quadSize=base*(kind==3 ? 1-f*.7F : 1+f*(kind==2 ? 1.6F : 1.4F));
        if(kind!=3) yd+=kind==2 ? .002 : .001;
        colors(f);
        setSpriteFromAge(sprites);
    }
    @Override public int getLightColor(float partialTick) {
        int ambient=super.getLightColor(partialTick);
        // Fire emits block light, not artificial full-strength sunlight indoors/night.
        return kind==2 ? ambient : net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.emissiveBlockLight(ambient);
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
}
