package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.create.CbcGcRecipeTypes;
import net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Repeated copies consume paper only; the original measured instrument is returned byte-for-byte. */
public final class CbcGcThermometerReportRecipe extends CustomRecipe {
    public CbcGcThermometerReportRecipe(CraftingBookCategory category){super(category);}
    private ItemStack find(CraftingInput input) {
        ItemStack tool=ItemStack.EMPTY;boolean paper=false;
        for(int i=0;i<input.size();i++) {
            var stack=input.getItem(i);if(stack.isEmpty())continue;
            if(stack.is(CbcGcModItems.THERMOMETER) && tool.isEmpty())tool=stack;
            else if(stack.is(Items.PAPER) && stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA)==null && !paper)paper=true;
            else return ItemStack.EMPTY;
        }
        var data=CbcGcDiagnosticItem.data(tool);
        return paper && !data.getBoolean("Measuring") && CbcGcDiagnosticReports.isDiagnostic(data.getCompound("Result"))
                && data.getCompound("Result").getInt("Kind")==0?tool:ItemStack.EMPTY;
    }
    @Override public boolean matches(CraftingInput input,Level level) {
        var tool=find(input);if(tool.isEmpty())return false;
        return !(level instanceof net.minecraft.server.level.ServerLevel server)
                || CbcGcDiagnosticReports.get(server).valid(CbcGcDiagnosticItem.data(tool).getCompound("Result"));
    }
    @Override public ItemStack assemble(CraftingInput input,HolderLookup.Provider provider) {
        var tool=find(input);return tool.isEmpty()?ItemStack.EMPTY:CbcGcDiagnosticReports.paper(CbcGcDiagnosticItem.data(tool).getCompound("Result"));
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        var remaining=NonNullList.withSize(input.size(),ItemStack.EMPTY);
        if(find(input).isEmpty())return remaining;
        for(int i=0;i<input.size();i++)if(input.getItem(i).is(CbcGcModItems.THERMOMETER))remaining.set(i,input.getItem(i).copyWithCount(1));
        return remaining;
    }
    @Override public boolean canCraftInDimensions(int w,int h){return w*h>=2;}
    @Override public RecipeSerializer<?> getSerializer(){return CbcGcRecipeTypes.THERMOMETER_REPORT.get();}
}
