package net.mcreator.cbcgc.potion;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class AmmoniumNitrateFuelMobEffect extends MobEffect {
    public AmmoniumNitrateFuelMobEffect() {
        // В 1.21.1 конструктор принимает (MobEffectCategory, int color)
        super(MobEffectCategory.HARMFUL, -9715022);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        // Замена обфусцированного метода m_6584_ (проверка, нужно ли применять тик эффекта)
        return true;
    }
}