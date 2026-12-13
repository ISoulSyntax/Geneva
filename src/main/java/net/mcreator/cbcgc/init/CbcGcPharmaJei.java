package net.mcreator.cbcgc.init;

import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import mezz.jei.api.*;
import mezz.jei.api.registration.*;
import net.mcreator.cbcgc.create.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import java.util.*;

@JeiPlugin
public final class CbcGcPharmaJei implements IModPlugin {
    private final List<CreateRecipeCategory<BasinRecipe>> categories=new ArrayList<>();
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("cbc_gc","pharma_jei");
    }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        categories.clear();
        for(var station:CbcGcPharmaStation.values()) {
            Block block=switch(station) {
                case AUTOCLAVE -> CbcGcModBlocks.AUTOCLAVE.get();
                case REACTOR -> CbcGcModBlocks.PHARMA_REACTOR.get();
                case PRESS -> CbcGcModBlocks.TABLET_PRESS.get();
                case PACKER -> CbcGcModBlocks.PHARMA_PACKER.get();
            };
            var category=new CreateRecipeCategory.Builder<>(BasinRecipe.class)
                    .addTypedRecipes(station::getType).catalyst(()->block).itemIcon(block)
                    .emptyBackground(177,103).build(station.getId(),info->new CbcGcPharmaCategory(info,station,block));
            categories.add(category);
            registration.addRecipeCategories(category);
        }
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        categories.forEach(category->category.registerRecipes(registration));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        categories.forEach(category->category.registerCatalysts(registration));
    }
}
