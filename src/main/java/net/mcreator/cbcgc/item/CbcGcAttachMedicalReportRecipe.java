package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcMedicalReport;
import net.mcreator.cbcgc.create.CbcGcRecipeTypes;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class CbcGcAttachMedicalReportRecipe extends CustomRecipe {
    public CbcGcAttachMedicalReportRecipe(CraftingBookCategory category){super(category);}
    private ItemStack[] inputs(CraftingInput input) {
        ItemStack paper=ItemStack.EMPTY,tube=ItemStack.EMPTY;
        for(int i=0;i<input.size();i++) {
            var stack=input.getItem(i);if(stack.isEmpty())continue;
            if(stack.is(Items.PAPER) && paper.isEmpty())paper=stack;
            else if(stack.is(CbcGcModItems.TEST_TUBE) && tube.isEmpty())tube=stack;
            else return null;
        }
        return CbcGcMedicalReport.matches(paper,tube)?new ItemStack[]{paper,tube}:null;
    }
    @Override public boolean matches(CraftingInput input,Level level){return inputs(input)!=null;}
    @Override public ItemStack assemble(CraftingInput input,HolderLookup.Provider registries) {
        var found=inputs(input);if(found==null)return ItemStack.EMPTY;
        var output=found[1].copyWithCount(1);var report=CbcGcMedicalReport.get(found[0]);
        CustomData.update(DataComponents.CUSTOM_DATA,output,root->root.put(CbcGcMedicalReport.KEY,report));
        return output;
    }
    @Override public boolean canCraftInDimensions(int width,int height){return width*height>=2;}
    @Override public RecipeSerializer<?> getSerializer(){return CbcGcRecipeTypes.ATTACH_MEDICAL_REPORT.get();}
}
