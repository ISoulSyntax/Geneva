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
            return new CbcGcVaporParticle(level, x, y, z, options, sprites);
        } catch (Throwable t) {
            LOG.error("Не удалось создать частицу пара rgb={} scale={} на {},{},{}",
                    options.rgb(), options.scale(), x, y, z, t);
            return null;
        }
    }
}
