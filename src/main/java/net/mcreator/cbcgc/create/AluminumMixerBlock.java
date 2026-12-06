package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlock;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Миксер Create, работающий с рецептами {@link CbcGcRecipeTypes#ALUMINUM_MIXING}.
 *
 * <p>Кинетика, рендер и проверка «под ним стоит чаша» не меняются: {@code getBasin()} у Create
 * ищет {@code worldPosition.below(2)} и проверяет {@code instanceof BasinBlockEntity}, а наша чаша
 * как раз наследуется от него.
 */
public class AluminumMixerBlock extends MechanicalMixerBlock {

    public AluminumMixerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends MechanicalMixerBlockEntity> getBlockEntityType() {
        return CbcGcBlockEntities.ALUMINUM_MIXER.get();
    }
}
