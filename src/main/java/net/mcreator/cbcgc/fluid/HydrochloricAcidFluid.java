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

public abstract class HydrochloricAcidFluid
extends BaseFlowingFluid {
    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(() -> (FluidType)CbcGcModFluidTypes.HYDROCHLORIC_ACID_TYPE.get(), () -> (Fluid)CbcGcModFluids.HYDROCHLORIC_ACID.get(), () -> (Fluid)CbcGcModFluids.FLOWING_HYDROCHLORIC_ACID.get()).explosionResistance(100.0f).tickRate(20).bucket(() -> (Item)CbcGcModItems.HYDROCHLORIC_ACID_BUCKET.get()).block(() -> (LiquidBlock)CbcGcModBlocks.HYDROCHLORIC_ACID.get());

    private HydrochloricAcidFluid() {
        super(PROPERTIES);
    }

    public static class Flowing
    extends HydrochloricAcidFluid {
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
    extends HydrochloricAcidFluid {
        public int getAmount(FluidState state) {
            return 8;
        }

        public boolean isSource(FluidState state) {
            return true;
        }
    }
}
