package net.mcreator.cbcgc.fluid;

import net.mcreator.cbcgc.init.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.block.state.StateDefinition;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/** Same source/flowing/type/block/bucket registration pattern as the other mod fluids. */
public abstract class FilteredWaterFluid extends BaseFlowingFluid {
    public static final Properties PROPERTIES=new Properties(CbcGcModFluidTypes.FILTERED_WATER_TYPE,
            CbcGcModFluids.FILTERED_WATER,CbcGcModFluids.FLOWING_FILTERED_WATER)
            .bucket(CbcGcModItems.FILTERED_WATER_BUCKET).block(()->(net.minecraft.world.level.block.LiquidBlock)CbcGcModBlocks.FILTERED_WATER.get())
            .tickRate(5).explosionResistance(100F);
    private FilteredWaterFluid() { super(PROPERTIES); }
    public static final class Source extends FilteredWaterFluid {
        @Override public int getAmount(FluidState state) { return 8; }
        @Override public boolean isSource(FluidState state) { return true; }
    }
    public static final class Flowing extends FilteredWaterFluid {
        @Override protected void createFluidStateDefinition(StateDefinition.Builder<Fluid,FluidState> builder) {
            super.createFluidStateDefinition(builder);builder.add(LEVEL);
        }
        @Override public int getAmount(FluidState state) { return state.getValue(LEVEL); }
        @Override public boolean isSource(FluidState state) { return false; }
    }
}
