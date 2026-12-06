package net.mcreator.cbcgc.block;

import net.mcreator.cbcgc.fluid.CbcGcInstantReactions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * Обычная жидкость, которая умеет запускать мгновенные реакции.
 *
 * <p>Кислоты и иприт — боевые вещества ({@link CbcGcAgentBlock}) и случайный тик у них уже
 * был. Отбеливатель и щёлочь — обычные жидкости, и без своего случайного тика реакция
 * «отбеливатель притёк к кислоте» не запускалась бы, если кислота стоит не первой.
 * Поэтому обычные жидкости тоже тикают, но обработчик сразу выходит, если вещество не
 * участвует ни в одной реакции ({@link CbcGcInstantReactions#onRandomTick}).
 */
public class CbcGcReactionFluidBlock extends LiquidBlock {

    public CbcGcReactionFluidBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        CbcGcInstantReactions.onRandomTick(level, pos, state);
    }
}
