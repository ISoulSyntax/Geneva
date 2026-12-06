package net.mcreator.cbcgc.fluid;

import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModFluidTypes;
import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * @see CbcGcCwaFluids - contact effect and the hook for future spread/leak behaviour.
 * @see CbcGcReactiveAgentFluid - почему проверка поджога живёт в тике жидкости
 */
public abstract class NapalmFluid
extends CbcGcReactiveAgentFluid {

    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(
            () -> (FluidType) CbcGcModFluidTypes.NAPALM_TYPE.get(),
            () -> (Fluid) CbcGcModFluids.NAPALM.get(),
            () -> (Fluid) CbcGcModFluids.FLOWING_NAPALM.get())
            .explosionResistance(100.0f)
            .tickRate(20)
            .bucket(() -> (Item) CbcGcModItems.NAPALM_BUCKET.get())
            .block(() -> (LiquidBlock) CbcGcModBlocks.NAPALM.get());

    private NapalmFluid() {
        super(PROPERTIES);
    }

    /**
     * Растекание от горящей лужи — сразу горящее.
     *
     * <p>Здесь важен не сам поджог, а <i>момент</i> его. Блок жидкости создаётся холодным —
     * так его создаёт вся ваниль, — и чтобы он стал горящим, нужен второй
     * {@code setBlock}. Если этот второй вызов случится позже, чем сервер отправит клиенту
     * пакеты, игрок увидит оба состояния: сначала обычный напалм, потом горящий.
     *
     * <p>Отправка пакетов происходит в {@code ServerChunkCache#tick()}, а тики жидкостей — в
     * том же тике уровня, но на несколько строк раньше. Поэтому проверка, сделанная прямо
     * здесь, попадает в ту же отправку и клиент получает только итоговое, горящее состояние.
     * Проверка, отложенная на {@code ServerTickEvent.Post}, опаздывает уже за отправкой и
     * мелькание возвращает — это и было причиной, почему просто «отложить на тик» не
     * помогало.
     *
     * <p>Ставить блоки здесь безопасно: {@code spreadTo} уже вернулся из своего
     * {@code setBlock}, то есть мы не внутри смены мира, а в тике жидкости.
     *
     * <p>Нитроглицерину такой перехват не нужен: у него нет горячего состояния и нет
     * горящей текстуры, мигать там нечему.
     */
    @Override
    protected void spreadTo(net.minecraft.world.level.LevelAccessor level, net.minecraft.core.BlockPos pos,
                            net.minecraft.world.level.block.state.BlockState blockState,
                            net.minecraft.core.Direction direction, FluidState fluidState) {
        super.spreadTo(level, pos, blockState, direction, fluidState);
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            CbcGcIgnitionReactions.onIgnitionCheck(serverLevel, pos, serverLevel.getBlockState(pos));
        }
    }

    public static class Flowing
    extends NapalmFluid {
        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }

    public static class Source
    extends NapalmFluid {
        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }
}