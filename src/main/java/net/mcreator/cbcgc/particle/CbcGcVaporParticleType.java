package net.mcreator.cbcgc.particle;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Тип частицы пара вещества.
 *
 * <p>Отдельный класс, а не анонимный, потому что {@code ParticleType} требует от класса
 * только кодеки, а всё остальное (как частица рисуется) задаёт провайдер на клиенте.
 *
 * @see net.mcreator.cbcgc.particle.CbcGcVaporParticle сам рисунок
 */
public class CbcGcVaporParticleType extends ParticleType<CbcGcVaporParticleOptions> {

    /**
     * {@code super(false)} - частица не обходит лимит частиц на чанк. Лимит нужен против
     * массового спавна, а пар над лужей это ровно несколько штук на источник, так что обойтись
     * можно без него.
     */
    public CbcGcVaporParticleType() {
        super(false);
    }

    @Override
    public MapCodec<CbcGcVaporParticleOptions> codec() {
        return CbcGcVaporParticleOptions.CODEC;
    }

    @Override
    public StreamCodec<? super RegistryFriendlyByteBuf, CbcGcVaporParticleOptions> streamCodec() {
        return CbcGcVaporParticleOptions.STREAM_CODEC;
    }
}
