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

public abstract class WoodAlcoholFluid
extends BaseFlowingFluid {
    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(() -> (FluidType)CbcGcModFluidTypes.WOOD_ALCOHOL_TYPE.get(), () -> (Fluid)CbcGcModFluids.WOOD_ALCOHOL.get(), () -> (Fluid)CbcGcModFluids.FLOWING_WOOD_ALCOHOL.get()).explosionResistance(100.0f).tickRate(20).bucket(() -> (Item)CbcGcModItems.WOOD_ALCOHOL_BUCKET.get()).block(() -> (LiquidBlock)CbcGcModBlocks.WOOD_ALCOHOL.get());

    private WoodAlcoholFluid() {
        super(PROPERTIES);
    }

    public static class Flowing
    extends WoodAlcoholFluid {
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
    extends WoodAlcoholFluid {
        public int getAmount(FluidState state) {
            return 8;
        }

        public boolean isSource(FluidState state) {
            return true;
        }
    }
}
