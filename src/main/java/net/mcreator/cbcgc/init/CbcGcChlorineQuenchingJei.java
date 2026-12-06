package net.mcreator.cbcgc.init;

import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.mcreator.cbcgc.create.CbcGcChlorineQuenchingCategory;
import net.mcreator.cbcgc.create.CbcGcChlorineQuenchingRecipe;
import net.mcreator.cbcgc.create.CbcGcRecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Категория JEI для закалки обдувом хлором.
 *
 * <p>Аналог {@link CbcGcAluminumMixingJei}: тип рецепта свой, поэтому JEI показывает его
 * только при явно зарегистрированной категории. Катализатор — вентилятор Create, иконка —
 * вентилятор и ведро хлора.
 */
@JeiPlugin
public class CbcGcChlorineQuenchingJei implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath("cbc_gc", "chlorine_quenching_jei");

    private static final ResourceLocation ENCASED_FAN =
            ResourceLocation.fromNamespaceAndPath("create", "encased_fan");

    private CreateRecipeCategory<CbcGcChlorineQuenchingRecipe> category;

    private static Item encasedFan() {
        return BuiltInRegistries.ITEM.get(ENCASED_FAN);
    }

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        category = new CreateRecipeCategory.Builder<>(CbcGcChlorineQuenchingRecipe.class)
                .addTypedRecipes(() -> CbcGcRecipeTypes.CHLORINE_QUENCHING)
                .catalyst(CbcGcChlorineQuenchingJei::encasedFan)
                .doubleItemIcon(encasedFan(), CbcGcModItems.CHLORINE_BUCKET.get())
                .emptyBackground(178, 72)
                .build(CbcGcRecipeTypes.CHLORINE_QUENCHING_RL,
                        CbcGcChlorineQuenchingCategory::new);

        registration.addRecipeCategories(category);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (category != null) {
            category.registerRecipes(registration);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (category != null) {
            category.registerCatalysts(registration);
        }
    }
}
