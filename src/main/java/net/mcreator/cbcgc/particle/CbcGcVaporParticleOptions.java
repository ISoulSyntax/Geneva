package net.mcreator.cbcgc.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.mcreator.cbcgc.init.CbcGcModParticles;

/**
 * Параметры нашей частицы пара: цвет и размер.
 *
 * <p>Отдельный тип нужен потому, что у ванильных частиц такого набора нет: {@code
 * SimpleParticleType} не несёт ничего, а {@code DustParticleOptions} даёт цвет и размер, но
 * рисуется непрозрачным квадратом, а не дымкой. Пар здесь должен быть одновременно мелким и
 * полупрозрачным, поэтому и опции, и частица свои.
 *
 * <p>Кодеки лежат здесь, а не объявляются интерфейсом: {@code ParticleOptions} требует от
 * реализации только {@link #getType()}, а сериализацию спрашивает у {@code ParticleType},
 * который и возвращает эти же поля.
 *
 * @param rgb цвет без альфы, {@code 0xRRGGBB}; альфой частица управляет сама
 * @param scale базовый размер в блоках
 * @see CbcGcVaporParticleType где кодеки отдаются наружу
 */
public record CbcGcVaporParticleOptions(int rgb, float scale) implements ParticleOptions {

    public static final MapCodec<CbcGcVaporParticleOptions> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.INT.fieldOf("rgb").forGetter(CbcGcVaporParticleOptions::rgb),
                    Codec.FLOAT.fieldOf("scale").forGetter(CbcGcVaporParticleOptions::scale)
            ).apply(instance, CbcGcVaporParticleOptions::new));

    public static final StreamCodec<ByteBuf, CbcGcVaporParticleOptions> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, CbcGcVaporParticleOptions::rgb,
                    ByteBufCodecs.FLOAT, CbcGcVaporParticleOptions::scale,
                    CbcGcVaporParticleOptions::new);

    @Override
    public ParticleType<?> getType() {
        return CbcGcModParticles.VAPOR.get();
    }
}
