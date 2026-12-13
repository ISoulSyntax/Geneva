package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;

/** Cartridge filtration only; not distillation or sterilisation. */
public final class CbcGcFilteringRecipe extends BasinRecipe {
    public CbcGcFilteringRecipe(ProcessingRecipeParams params) {
        super(CbcGcRecipeTypes.FILTERING_INFO,params);
    }

    /** Simulate a complete batch on copies first, then commit it exactly once. */
    public boolean apply(CbcGcFilterBasinBlockEntity basin,boolean simulate) {
        return evaluate(basin,simulate)==Status.READY;
    }
    enum Status { MISSING, BLOCKED, READY }
    Status evaluate(CbcGcFilterBasinBlockEntity basin,boolean simulate) {
        var inputs=copy(basin.inputItems);
        var outputs=copy(basin.outputItems);
        var cartridge=basin.activeFilter.getStackInSlot(0).copy();
        boolean usedCartridge=false;
        var filter=net.mcreator.cbcgc.init.CbcGcFoundationMaterials.item("laboratory_filter");
        for(var ingredient:getIngredients()) {
            if(ingredient.test(new net.minecraft.world.item.ItemStack(filter))) {
                if(usedCartridge)return Status.MISSING;
                if(cartridge.isEmpty()) {
                    // Prefer a previously used cartridge when one has been reinserted.
                    int selected=-1;
                    for(int i=0;i<inputs.getSlots();i++)
                        if(inputs.getStackInSlot(i).is(filter) && (selected<0 ||
                                CbcGcFilterCartridge.remaining(inputs.getStackInSlot(i))<
                                CbcGcFilterCartridge.remaining(inputs.getStackInSlot(selected))))selected=i;
                    if(selected>=0)cartridge=inputs.extractItem(selected,1,false);
                }
                if(cartridge.isEmpty() || CbcGcFilterCartridge.remaining(cartridge)<=0)return Status.MISSING;
                usedCartridge=true;
                continue;
            }
            boolean found=false;
            for(int slot=0;slot<inputs.getSlots();slot++)
                if(ingredient.test(inputs.getStackInSlot(slot)) && !inputs.extractItem(slot,1,true).isEmpty()) {
                    inputs.extractItem(slot,1,false);found=true;break;
                }
            if(!found)return Status.MISSING;
        }
        var remaining=basin.input.getFluid().copy();
        for(var ingredient:getFluidIngredients()) {
            if(!ingredient.test(remaining) || remaining.getAmount()<ingredient.amount())return Status.MISSING;
            remaining.shrink(ingredient.amount());
        }
        for(var result:getRollableResults()) {
            if(result.getChance()!=1)return Status.MISSING; // No rerolling on simulation.
            if(usedCartridge && result.getStack().is(net.mcreator.cbcgc.init.CbcGcModItems.SPENT_LABORATORY_FILTER.get())
                    && CbcGcFilterCartridge.remaining(cartridge)>1)continue;
            if(!net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(outputs,result.getStack().copy(),false).isEmpty())return Status.BLOCKED;
        }
        var fluidOutput=new net.neoforged.neoforge.fluids.capability.templates.FluidTank(CbcGcFilterBasinBlockEntity.CAPACITY);
        fluidOutput.setFluid(basin.output.getFluid().copy());
        for(var fluid:getFluidResults())
            if(fluidOutput.fill(fluid.copy(),net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)!=fluid.getAmount())return Status.BLOCKED;
        if(simulate)return Status.READY;
        if(usedCartridge) {
            CbcGcFilterCartridge.use(cartridge);
            if(CbcGcFilterCartridge.remaining(cartridge)==0)cartridge=net.minecraft.world.item.ItemStack.EMPTY;
        }
        if(usedCartridge)basin.activeFilter.setStackInSlot(0,cartridge);
        commit(basin.inputItems,inputs);
        commit(basin.outputItems,outputs);
        basin.input.setFluid(remaining);
        basin.output.setFluid(fluidOutput.getFluid());
        basin.changed();
        return Status.READY;
    }
    private static void commit(net.neoforged.neoforge.items.ItemStackHandler target,net.neoforged.neoforge.items.ItemStackHandler source) {
        for(int slot=0;slot<source.getSlots();slot++)
            if(!net.minecraft.world.item.ItemStack.matches(target.getStackInSlot(slot),source.getStackInSlot(slot)))
                target.setStackInSlot(slot,source.getStackInSlot(slot));
    }
    private static net.neoforged.neoforge.items.ItemStackHandler copy(net.neoforged.neoforge.items.ItemStackHandler original) {
        var copy=new net.neoforged.neoforge.items.ItemStackHandler(original.getSlots());
        for(int i=0;i<original.getSlots();i++)copy.setStackInSlot(i,original.getStackInSlot(i).copy());
        return copy;
    }
}
