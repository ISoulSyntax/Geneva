package net.mcreator.cbcgc.potion;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class CrystalBlueHighMobEffect extends MobEffect {
    public CrystalBlueHighMobEffect() {
        // В 1.21.1 конструктор принимает (MobEffectCategory, int color)
        super(MobEffectCategory.BENEFICIAL, -9594944);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        // Замена обфусцированного метода m_6584_ (проверка, нужно ли применять тик эффекта)
        return true;
    }
}