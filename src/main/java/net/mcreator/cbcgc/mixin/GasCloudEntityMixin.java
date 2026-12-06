package net.mcreator.cbcgc.mixin;

import net.mcreator.cbcgc.gasmask.CbcGcGasMaskFilters;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Защита от облака жидкостного снаряда Create: Big Cannons.
 *
 * <p>Облако — сущность CBC, и его {@code isBlockedBy} возвращает «надета ли маска» через
 * собственный {@code GasMaskItem.isWearingWorkingMask}. Для наших веществ этого мало: облако
 * должно требовать фильтр, а не просто маску. Миксин подменяет ответ только для облаков,
 * которые собраны из наших эффектов; чужие облака (пороховой дым CBC и т.п.) остаются с
 * прежним поведением.
 *
 * <p>{@link Pseudo} обязателен: без CBC класс-цель отсутствует, и без него миксин уронил бы
 * загрузку.
 */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.GasCloudEntity")
public abstract class GasCloudEntityMixin {

    @Shadow
    private PotionContents potionContents;

    @Inject(method = "isBlockedBy(Lnet/minecraft/world/entity/LivingEntity;)Z",
        at = @At("HEAD"), cancellable = true)
    private void cbcGc$filterOnlyProtection(LivingEntity entity,
                                            CallbackInfoReturnable<Boolean> cir) {
        String agentKey = CbcGcGasMaskFilters.agentOfCloud(potionContents);
        if (agentKey != null) {
            // Облако живёт по тику и спрашивает каждого, поэтому exposureTicks = 1.
            cir.setReturnValue(CbcGcGasMaskFilters.protects(entity, agentKey, 1));
        }
    }
}
