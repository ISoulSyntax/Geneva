package net.mcreator.cbcgc.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;

/**
 * Провайдер частицы пара: превращает параметры в частицу на клиенте.
 *
 * <p>Экземпляр создаётся движком один раз на тип частицы, поэтому набор спрайтов и хранится
 * здесь, а не в частице. Скорость, переданная в {@code createParticle}, намеренно
 * игнорируется: движение у нашей дымки задаёт сама частица, см.
 * {@link CbcGcVaporParticle}.
 *
 * <p>{@code createParticle} обёрнут в try/catch намеренно. Вызывающий код на клиенте глушит
 * любые исключения и ограничивается строкой в лог, поэтому упавшая частица выглядит как
 * «мод не работает, а логов нет» - ровно тот симптом, который уже однажды сбивал с толку.
 *
 * @see CbcGcParticleClient где подключается
 */
public class CbcGcVaporParticleProvider implements ParticleProvider<CbcGcVaporParticleOptions> {

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger("cbc_gc/vapor_particle");

    private final SpriteSet sprites;

    public CbcGcVaporParticleProvider(SpriteSet sprites) {
        this.sprites = sprites;
    }

    @Override
    public Particle createParticle(CbcGcVaporParticleOptions options, ClientLevel level,
            double x, double y, double z, double xd, double yd, double zd) {
        try {
            if(!Float.isFinite(options.scale()) || options.scale()<=0)return null;
            if(!net.mcreator.cbcgc.config.CbcGcFogClientConfig.experimentalFog())
                return new CbcGcVaporParticle(level,x,y,z,options,sprites);
            SpriteSet experimental=net.mcreator.cbcgc.particle.fog.CbcGcFogClient.spriteSet();
            if(experimental==null)return null;
            int lifetime=80+level.random.nextInt(40);
            if(!net.mcreator.cbcgc.particle.fog.CbcGcFogClient.admit(level,x,y,z,lifetime))return null;
            // Densify on the client, not with extra packets or server cells.
            int layers=net.mcreator.cbcgc.config.CbcGcFogClientConfig.quality().layers;
            for(int i=1;i<layers;i++) {
                // Stratified low-discrepancy placement: avoid random clumps and holes.
                double angle=i*2.399963229728653;
                double radius=Math.sqrt((double)i/layers)*options.scale();
                double sx=x+Math.cos(angle)*radius;
                double sy=y+((i*.618033988749895)%1-.5)*options.scale()*.6;
                double sz=z+Math.sin(angle)*radius;
                int life=80+level.random.nextInt(40);
                if(net.mcreator.cbcgc.particle.fog.CbcGcFogClient.admit(level,sx,sy,sz,life))
                    net.minecraft.client.Minecraft.getInstance().particleEngine.add(
                            new CbcGcExperimentalVaporParticle(level,sx,sy,sz,options,experimental,life));
            }
            return new CbcGcExperimentalVaporParticle(level, x, y, z, options, experimental,lifetime);
        } catch (RuntimeException t) {
            LOG.error("Не удалось создать частицу пара rgb={} scale={} на {},{},{}",
                    options.rgb(), options.scale(), x, y, z, t);
            return null;
        }
    }
}
