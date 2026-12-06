package net.mcreator.cbcgc.potion;

import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ожог слизистых от паров кислоты.
 *
 * <p>Отдельный эффект от «пропитан кислотой»: тот, кто окунулся, получает ожог кожи, а тот,
 * кто только надышался паров, — раздражение дыхательных путей.
 *
 * <p>Иконка эффекта — ведро той кислоты, которой надышались: у каждого вещества свой эффект
 * ({@code sulfuric_acid_vapor}, {@code peracetic_acid_vapor}) и своя текстура в
 * {@code textures/mob_effect/}. Один общий эффект на обе кислоты показывал бы не то ведро.
 *
 * <p>Урон идёт {@code cbc_gc:chemical} (броня не режет): это дыхание, а не кожа. Маска с
 * подходящим фильтром эффект не накладывает вовсе.
 */
public class AcidVaporMobEffect extends MobEffect {

    public AcidVaporMobEffect(int color) {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel level) {
            entity.hurt(CbcGcDamageTypes.chemical(level), 1.0F);
        }
        return true;
    }
}
