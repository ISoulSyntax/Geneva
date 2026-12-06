package net.mcreator.cbcgc.potion;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;

import java.util.function.Consumer;

public class CrystalBlueAddictionMobEffect extends MobEffect {
    public CrystalBlueAddictionMobEffect() {
        // В 1.21.1 конструктор принимает (MobEffectCategory, int color)
        super(MobEffectCategory.HARMFUL, -16737844);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        // Замена обфусцированного метода m_6584_
        return true;
    }

    @Override
    public void initializeClient(Consumer<IClientMobEffectExtensions> consumer) {
        consumer.accept(new IClientMobEffectExtensions() {
            @Override
            public boolean isVisibleInGui(MobEffectInstance effect) {
                return false;
            }
        });
    }
}