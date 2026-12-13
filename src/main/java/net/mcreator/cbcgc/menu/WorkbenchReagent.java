package net.mcreator.cbcgc.menu;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.mcreator.cbcgc.bio.CbcGcPathogenType;
import net.mcreator.cbcgc.bio.CbcGcTubePathogens;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcTestTubeItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/** Game crafting costs, in physical arm order. All three ports require a full tube. */
public enum WorkbenchReagent {
    WATER(CbcGcModFluids.FILTERED_WATER),
    JUICE(CbcGcModFluids.APPLE_JUICE),
    PASTE(CbcGcModFluids.STARCH_PASTE),
    COATING(CbcGcModFluids.COATING_SOLUTION),
    BRINE(CbcGcModFluids.BRINE),
    DISTILLED(CbcGcModFluids.DISTILLED_WATER);

    public static final int AMOUNT=CbcGcTestTubeItem.CAPACITY;
    private final Supplier<? extends Fluid> fluid;
    WorkbenchReagent(Supplier<? extends Fluid> fluid) {this.fluid=fluid;}

    private static final Map<CbcGcPathogenType,List<WorkbenchReagent>> RECIPES=Map.of(
            CbcGcPathogenType.VIRUS, List.of(WATER,JUICE,PASTE),
            CbcGcPathogenType.BACTERIA, List.of(WATER,BRINE,JUICE),
            CbcGcPathogenType.FUNGUS, List.of(JUICE,PASTE,COATING),
            CbcGcPathogenType.PARASITE, List.of(BRINE,PASTE,WATER),
            CbcGcPathogenType.PRION, List.of(DISTILLED,BRINE,COATING),
            CbcGcPathogenType.NANOVIRUS, List.of(DISTILLED,COATING,JUICE));

    public static List<WorkbenchReagent> forType(CbcGcPathogenType type) {
        return RECIPES.get(type);
    }

    public boolean accepts(ItemStack stack) {
        if(!stack.is(CbcGcModItems.TEST_TUBE) || stack.getCount()!=1 || CbcGcTubePathogens.sample(stack))return false;
        var contents=stack.get(CbcGcModDataComponents.TUBE_FLUID);
        return contents!=null && contents.getAmount()==AMOUNT && contents.getFluid()==fluid.get();
    }

    public Component requirement(int arm) {
        return Component.translatable("screen.cbc_gc.supply.arm",arm+1,new FluidStack(fluid.get(),AMOUNT).getHoverName(),AMOUNT);
    }

    /** A clean display stack; never inserted into the inventory by the workbench. */
    public ItemStack displayTube() {
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        CbcGcTestTubeItem.handler(tube).fill(new FluidStack(fluid.get(),AMOUNT),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        return tube;
    }
}
