package net.mcreator.cbcgc.potion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;

/**
 * Ацетонпероксид на человеке.
 *
 * <p>Единственный эффект мода, который ничего не делает сам по себе. Это не недоработка,
 * а содержание вещества: ацетонпероксид не яд и не едкая жидкость, он не прилипает и не
 * впитывается, а просто лежит на одежде слоем кристаллов. Нитрат аммония при этом отравляет,
 * нитроглицерин наносит урон, и от «боевого вещества» ожидают именно вреда — а здесь вреда
 * нет, и придумывать его ради единообразия значило бы соврать о веществе.
 *
 * <p>Что он делает — так это отвечает на удар. Само срабатывание вынесено в
 * {@link #detonateIfSoaked}, потому что эффект не умеет узнать о полученном уроне: тик
 * эффекта об уроне ничего не знает, и единственное честное место для такого вопроса —
 * событие урона.
 *
 * <p>Поэтому класс почти пустой. Это осознанно: писать сюда что-нибудь ради объёма значило бы
 * либо придумать ацетонпероксиду отравление, которого у него нет, либо дублировать урон,
 * который и так наносит взрыв.
 *
 * @see net.mcreator.cbcgc.fluid.CbcGcAcetonePeroxideEvents - откуда приходит удар
 * @see net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions#onEntityDisturbance - срабатывание лужи
 */
public class AcetonePeroxideMobEffect extends MobEffect {

    /**
     * Цвет — белый кристалл.
     *
     * <p>Не белый до конца: в полоске эффекта чистый белый сливается с ванильной бледной
     * полоской сытости, а ацетонпероксид обязан читаться как отдельное вещество. Тёплый
     * оттенок кристалла отделён от него ровно настолько, чтобы не спутать.
     */
    private static final int COLOR = 0xF2EFE4;

    // Мощность подрыва: см. CbcGcConfig.acetonePeroxideSoakedPower().

    public AcetonePeroxideMobEffect() {
        // В 1.21.1 конструктор принимает (MobEffectCategory, int color)
        super(MobEffectCategory.HARMFUL, COLOR);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        // Тик эффекта не нужен: вреда от вещества нет, а срабатывание привязано к удару, а не
        // к времени. Тикать вхолостую двадцать раз в секунду ради ничего — лишняя работа на
        // каждой сущности с эффектом.
        return false;
    }

    /**
     * Срабатывает ли вещество на этой сущности от полученного удара.
     *
     * <p>Эффект снимается <b>до</b> взрыва, и это условие завершимости, а не аккуратность:
     * взрыв бьёт по всем, в том числе по тому, кто его вызвал. Оставься эффект на месте, он
     * сработал бы от урона собственного взрыва, а тот — снова от него, и через несколько
     * тиков игрок улетел бы за пределы видимой области.
     *
     * <p>Кулдауна, как у промокшего нитроглицерином, здесь нет и быть не должно: взрыв
     * снимает эффект, а лужа ацетонпероксида под ногами срабатывает от прикосновения ещё
     * до того, как вещество успевает наложиться. Повторно наложить его нечем.
     */
    public static boolean detonateIfSoaked(ServerLevel level, LivingEntity entity) {
        if (!entity.hasEffect(CbcGcModMobEffects.ACETONE_PEROXIDE)) {
            return false;
        }
        if (!entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        entity.removeEffect(CbcGcModMobEffects.ACETONE_PEROXIDE);
        level.explode(null, entity.getX(), entity.getY(), entity.getZ(),
            CbcGcConfig.acetonePeroxideSoakedPower(), Level.ExplosionInteraction.BLOCK);
        return true;
    }
}