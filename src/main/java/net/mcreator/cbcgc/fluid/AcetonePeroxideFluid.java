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

/**
 * Ацетонпероксид — триацетонтрипероксид, он же TATP.
 *
 * <p>Единственное вещество мода, которое не яд и не горит, а просто взрывается от того, что
 * его потревожили. Поэтому оно наследует не {@code BaseFlowingFluid}, а общий с напалмом и
 * нитроглицерином {@link CbcGcReactiveAgentFluid}: тик жидкости — это единственное место,
 * где лужа узнаёт про огонь вокруг, и ацетонпероксиду он нужен не меньше, чем им.
 *
 * @see CbcGcIgnitionReactions#onEntityDisturbance - главный повод: прикосновение
 * @see CbcGcCwaFluids - контакт с сущностью и то, чем ацетонпероксид на неё действует
 */
public abstract class AcetonePeroxideFluid
extends CbcGcReactiveAgentFluid {
    public static final BaseFlowingFluid.Properties PROPERTIES = new BaseFlowingFluid.Properties(() -> (FluidType)CbcGcModFluidTypes.ACETONE_PEROXIDE_TYPE.get(), () -> (Fluid)CbcGcModFluids.ACETONE_PEROXIDE.get(), () -> (Fluid)CbcGcModFluids.FLOWING_ACETONE_PEROXIDE.get()).explosionResistance(100.0f).tickRate(20).bucket(() -> (Item)CbcGcModItems.ACETONE_PEROXIDE_BUCKET.get()).block(() -> (LiquidBlock)CbcGcModBlocks.ACETONE_PEROXIDE.get());

    private AcetonePeroxideFluid() {
        super(PROPERTIES);
    }

    public static class Flowing
    extends AcetonePeroxideFluid {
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
    extends AcetonePeroxideFluid {
        public int getAmount(FluidState state) {
            return 8;
        }

        public boolean isSource(FluidState state) {
            return true;
        }
    }
}
