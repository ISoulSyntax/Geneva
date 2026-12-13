package net.mcreator.cbcgc.init;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.mcreator.cbcgc.particle.CbcGcVaporParticleOptions;
import net.mcreator.cbcgc.particle.CbcGcVaporParticleType;

/**
 * Типы частиц мода.
 *
 * <p>Пока тут одна частица - пар вещества, см.
 * {@link net.mcreator.cbcgc.compat.CbcGcAgentVapor}.
 */
public class CbcGcModParticles {

    /**
     * Реестр типизирован как {@code ParticleType<?>}, а не {@code ParticleType<CbcGcVaporParticleOptions>}.
     *
     * <p>Именно так он устроен в самой игре: {@code Registries.PARTICLE_TYPE} - это ключ на
     * {@code Registry<ParticleType<?>>}, и никакой другой тип туда не завести нельзя. Конкретный
     * тип живёт в конкретном владельце - здесь в {@code VAPOR}, и возвращается уже сужённым
     * типом через {@link #vapor()}.
     */
    public static final DeferredRegister<ParticleType<?>> REGISTRY =
            DeferredRegister.<ParticleType<?>>create(Registries.PARTICLE_TYPE, "cbc_gc");

    public static final DeferredHolder<ParticleType<?>, CbcGcVaporParticleType> VAPOR =
            REGISTRY.register("vapor", CbcGcVaporParticleType::new);
    public static final DeferredHolder<ParticleType<?>,net.minecraft.core.particles.SimpleParticleType> EXPERIMENTAL_FOG =
            REGISTRY.register("experimental_fog",()->new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>,net.minecraft.core.particles.SimpleParticleType> FIRE_CORE =
            REGISTRY.register("fire_core",()->new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>,net.minecraft.core.particles.SimpleParticleType> FIRE_WISP =
            REGISTRY.register("fire_wisp",()->new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>,net.minecraft.core.particles.SimpleParticleType> FIRE_SMOKE =
            REGISTRY.register("fire_smoke",()->new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>,net.minecraft.core.particles.SimpleParticleType> FIRE_EMBER =
            REGISTRY.register("fire_ember",()->new net.minecraft.core.particles.SimpleParticleType(false));

    /**
     * Тип частицы пара, уже с параметрами.
     *
     * <p>Каст безопасный и ровно в одном месте: значение {@link #VAPOR} зарегистрировано
     * фабрикой {@link CbcGcVaporParticleType}, других вариантов у него быть не может. Нужен
     * потому, что {@code registerSpriteSet} принимает {@code ParticleType<T>} с уже известным
     * {@code T}, а из реестра приходит {@code ParticleType<?>}, из которого {@code T} не
     * выводится.
     *
     * @see net.mcreator.cbcgc.particle.CbcGcParticleClient где он и нужен
     */
    @SuppressWarnings("unchecked")
    public static ParticleType<CbcGcVaporParticleOptions> vapor() {
        return (ParticleType<CbcGcVaporParticleOptions>) VAPOR.get();
    }

    private CbcGcModParticles() {
    }
}
