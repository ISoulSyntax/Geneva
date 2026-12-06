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
 */
public abstract class PeraceticAcidFluid
extends BaseFlowingFluid {

    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(
            () -> (FluidType) CbcGcModFluidTypes.PERACETIC_ACID_TYPE.get(),
            () -> (Fluid) CbcGcModFluids.PERACETIC_ACID.get(),
            () -> (Fluid) CbcGcModFluids.FLOWING_PERACETIC_ACID.get())
            .explosionResistance(100.0f)
            .tickRate(20)
            .bucket(() -> (Item) CbcGcModItems.PERACETIC_ACID_BUCKET.get())
            .block(() -> (LiquidBlock) CbcGcModBlocks.PERACETIC_ACID.get());

    private PeraceticAcidFluid() {
        super(PROPERTIES);
    }

    public static class Flowing
    extends PeraceticAcidFluid {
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
    extends PeraceticAcidFluid {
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