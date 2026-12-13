package net.mcreator.cbcgc.init;

import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import mezz.jei.api.*;
import mezz.jei.api.registration.*;
import net.mcreator.cbcgc.create.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;

@JeiPlugin
public final class CbcGcFilteringJei implements IModPlugin {
    private CreateRecipeCategory<BasinRecipe> category;
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("cbc_gc","filtering_jei");
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static RecipeType<BasinRecipe> type() { return (RecipeType)CbcGcRecipeTypes.FILTERING; }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        category=new CreateRecipeCategory.Builder<>(BasinRecipe.class)
                .addTypedRecipes(CbcGcFilteringJei::type)
                .catalyst(()->CbcGcModBlocks.FILTER_BASIN.get())
                .doubleItemIcon(CbcGcModBlocks.FILTER_BASIN.get(),CbcGcFoundationMaterials.item("laboratory_filter"))
                .emptyBackground(177,103).build(CbcGcRecipeTypes.FILTERING_RL,CbcGcFilteringCategory::new);
        registration.addRecipeCategories(category);
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        if(category!=null)category.registerRecipes(registration);
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if(category!=null)category.registerCatalysts(registration);
    }
}
