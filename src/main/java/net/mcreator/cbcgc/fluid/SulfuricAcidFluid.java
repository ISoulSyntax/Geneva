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
public abstract class SulfuricAcidFluid
extends BaseFlowingFluid {

    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(
            () -> (FluidType) CbcGcModFluidTypes.SULFURIC_ACID_TYPE.get(),
            () -> (Fluid) CbcGcModFluids.SULFURIC_ACID.get(),
            () -> (Fluid) CbcGcModFluids.FLOWING_SULFURIC_ACID.get())
            .explosionResistance(100.0f)
            .tickRate(20)
            .bucket(() -> (Item) CbcGcModItems.SULFURIC_ACID_BUCKET.get())
            .block(() -> (LiquidBlock) CbcGcModBlocks.SULFURIC_ACID.get());

    private SulfuricAcidFluid() {
        super(PROPERTIES);
    }

    public static class Flowing
    extends SulfuricAcidFluid {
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
    extends SulfuricAcidFluid {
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