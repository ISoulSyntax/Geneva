package net.mcreator.cbcgc.particle;

import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.mcreator.cbcgc.init.CbcGcModParticles;

/**
 * Клиентская регистрация частиц.
 *
 * <p>Класс грузится только на клиенте: подписка ставится вручную из конструктора
 * {@code CbcGcMod} под {@code FMLEnvironment.dist == Dist.CLIENT}, так же как и рендереры
 * Create, - потому что и здесь класс тянет за собой клиентские классы частиц.
 *
 * <p>{@code registerSpriteSet} выбран вместо {@code registerSpecial} потому, что нашей дымке
 * нужна текстура из атласа частиц, а свой набор спрайтов у неё нет.
 *
 * <p>Лога о регистрации здесь нет намеренно, хотя ставить его хочется: если провайдер не
 * зарегистрируется, клиент теряет все частицы и пишет на каждый пакет только
 * {@code Could not spawn particle effect}, а сам факт подписки нигде не виден. Проверять
 * приходится счётчиком этой строки в логе, и она равна нулю - то есть провайдер
 * зарегистрировался. Логировать то же самое на каждом старте значит засорить лог строкой,
 * которую всё равно никто не смотрит.
 */
public final class CbcGcParticleClient {

    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(CbcGcModParticles.vapor(), CbcGcVaporParticleProvider::new);
        event.registerSpriteSet(CbcGcModParticles.EXPERIMENTAL_FOG.get(),sprites->{
            net.mcreator.cbcgc.particle.fog.CbcGcFogClient.sprites(sprites);
            return (type,level,x,y,z,dx,dy,dz)->{
                if(!net.mcreator.cbcgc.particle.fog.CbcGcFogClient.admit(level,x,y,z,100))return null;
                return new net.mcreator.cbcgc.particle.fog.CbcGcDecorativeFogParticle(
                        level,x,y,z,0xF9F7F2,1.5F,sprites,100,
                        net.mcreator.cbcgc.particle.fog.CbcGcDecorativeFogParticle.Style.HAZE);
            };
        });
        event.registerSpriteSet(CbcGcModParticles.FIRE_CORE.get(),sprites->(type,level,x,y,z,dx,dy,dz)->new CbcGcFlameParticle(level,x,y,z,dx,dy,dz,sprites,0));
        event.registerSpriteSet(CbcGcModParticles.FIRE_WISP.get(),sprites->(type,level,x,y,z,dx,dy,dz)->new CbcGcFlameParticle(level,x,y,z,dx,dy,dz,sprites,1));
        event.registerSpriteSet(CbcGcModParticles.FIRE_SMOKE.get(),sprites->(type,level,x,y,z,dx,dy,dz)->new CbcGcFlameParticle(level,x,y,z,dx,dy,dz,sprites,2));
        event.registerSpriteSet(CbcGcModParticles.FIRE_EMBER.get(),sprites->(type,level,x,y,z,dx,dy,dz)->new CbcGcFlameParticle(level,x,y,z,dx,dy,dz,sprites,3));
    }

    private CbcGcParticleClient() {
    }
}
