package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemStackHandler;

/** A batch is paid for only when its entire result fits. */
public final class CbcGcPharmaRecipe extends BasinRecipe {
    enum Status { MISSING, BLOCKED, READY }

    CbcGcPharmaRecipe(CbcGcPharmaStation station,ProcessingRecipeParams params) {
        super(station,params);
    }
    @Override protected int getMaxInputCount() { return 9; }
    @Override protected int getMaxOutputCount() { return 1; }
    @Override protected int getMaxFluidInputCount() { return 1; }
    @Override protected int getMaxFluidOutputCount() { return 0; }
    @Override protected boolean canRequireHeat() { return false; }

    Status evaluate(CbcGcPharmaBlockEntity machine,boolean commit) {
        if(getIngredients().isEmpty() || getIngredients().size()>machine.input.getSlots() || getRollableResults().size()!=1
                || !getFluidResults().isEmpty() || getFluidIngredients().size()>1)return Status.MISSING;
        int water=0;
        if(!getFluidIngredients().isEmpty()) {
            var ingredient=getFluidIngredients().getFirst();
            water=ingredient.amount();
            if(machine.water()==null || !ingredient.test(machine.water().getFluid())
                    || machine.water().getFluidAmount()<water)return Status.MISSING;
        }
        int[] cost=new int[machine.input.getSlots()];
        if(!allocate(machine.input,0,cost,0))return Status.MISSING;
        var result=getRollableResults().getFirst();
        if(result.getChance()!=1 || result.getStack().isEmpty())return Status.MISSING;
        if(!machine.output.insertItem(0,result.getStack().copy(),true).isEmpty())return Status.BLOCKED;
        if(commit) {
            // Legacy packers may hold stacks of tablets. extractItem caps a withdrawal
            // at today's stack limit (one), so debit the allocated count directly.
            for(int i=0;i<cost.length;i++)if(cost[i]>0) {
                var stack=machine.input.getStackInSlot(i);
                machine.input.setStackInSlot(i,stack.copyWithCount(stack.getCount()-cost[i]));
            }
            if(water>0)machine.water().drain(water,FluidAction.EXECUTE);
            machine.output.insertItem(0,result.getStack().copy(),false);
        }
        return Status.READY;
    }
    // Tags may overlap. Never allocate one item to two ingredients.
    private boolean allocate(ItemStackHandler input,int index,int[] cost,int first) {
        if(index==getIngredients().size())return true;
        var ingredient=getIngredients().get(index);
        for(int i=first;i<cost.length;i++) {
            var stack=input.getStackInSlot(i);
            if(stack.getCount()<=cost[i] || !ingredient.test(stack))continue;
            cost[i]++;
            // Equal consecutive ingredients are interchangeable; avoid enumerating 8! permutations.
            int next=index+1;
            boolean repeated=next<getIngredients().size() && ingredient.equals(getIngredients().get(next));
            if(allocate(input,next,cost,repeated?i:0))return true;
            cost[i]--;
        }
        return false;
    }
}
