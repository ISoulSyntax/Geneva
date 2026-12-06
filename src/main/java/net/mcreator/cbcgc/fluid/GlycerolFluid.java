package net.mcreator.cbcgc.fluid;

import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModFluidTypes;
import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;

public abstract class GlycerolFluid
extends BaseFlowingFluid {
    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(() -> (FluidType)CbcGcModFluidTypes.GLYCEROL_TYPE.get(), () -> (Fluid)CbcGcModFluids.GLYCEROL.get(), () -> (Fluid)CbcGcModFluids.FLOWING_GLYCEROL.get()).explosionResistance(100.0f).tickRate(20).bucket(() -> (Item)CbcGcModItems.GLYCEROL_BUCKET.get()).block(() -> (LiquidBlock)CbcGcModBlocks.GLYCEROL.get());

    private GlycerolFluid() {
        super(PROPERTIES);
    }

    public static class Flowing
    extends GlycerolFluid {
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(new Property[]{LEVEL});
        }

        public int getAmount(FluidState state) {
            return (Integer)state.getValue((Property)LEVEL);
        }

        public boolean isSource(FluidState state) {
            return false;
        }
    }

    public static class Source
    extends GlycerolFluid {
        public int getAmount(FluidState state) {
            return 8;
        }

        public boolean isSource(FluidState state) {
            return true;
        }
    }
}
