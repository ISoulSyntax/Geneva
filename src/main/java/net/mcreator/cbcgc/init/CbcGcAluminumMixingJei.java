package net.mcreator.cbcgc.init;

import com.simibubi.create.compat.jei.category.BasinCategory;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.mcreator.cbcgc.create.CbcGcMixingCategory;
import net.mcreator.cbcgc.create.CbcGcRecipeTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Категория JEI для наших рецептов смешивания {@code cbc_gc:aluminum_mixing}.
 *
 * <p>Без неё рецепты не видны вообще: JEI показывает только рецепты того типа, для которого
 * зарегистрирована хотя бы одна категория, а тип {@code cbc_gc:aluminum_mixing} — наш собственный,
 * и у Create категории под него нет.
 *
 * <p>Саму отрисовку берём у Create, потому что наш рецепт — это {@link BasinRecipe} с другим
 * лимитом на число жидкостей, а категория Create рассчитана именно на такой рецепт. Но готовая
 * {@code MixingCategory} не подходит: её анимация намертво зашита на {@code AnimatedMixer},
 * который рисует {@code create:mechanical_mixer} и {@code create:basin}, а собрать свой
 * вариант у Create нельзя — конструктор {@code MixingCategory} и её внутренний enum
 * {@code MixingType} имеют package-private видимость. Поэтому используется
 * {@link CbcGcMixingCategory}: прямой наследник {@link BasinCategory} (тот же базовый класс,
 * на котором построена сама {@code MixingCategory}), отличающийся ровно одной анимацией —
 * нашей, с нашими чашей и миксером. Иконка в каталоге тоже наша.
 */
@JeiPlugin
public class CbcGcAluminumMixingJei implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath("cbc_gc", "aluminum_mixing_jei");

    private CreateRecipeCategory<BasinRecipe> category;

    /**
     * Наш {@code RecipeType} параметризован {@code AluminumMixingRecipe}, а категория Create ждёт
     * {@code BasinRecipe}. Типы рецептов — стираемые обёртки над сериализатором, поэтому
     * приведение безопасно: наш сериализатор отдаёт объект, который {@code BasinRecipe} уже является.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static RecipeType<BasinRecipe> aluminumMixingType() {
        return (RecipeType) CbcGcRecipeTypes.ALUMINUM_MIXING;
    }

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        category = new CreateRecipeCategory.Builder<>(BasinRecipe.class)
                .addTypedRecipes(CbcGcAluminumMixingJei::aluminumMixingType)
                .catalyst(() -> CbcGcModBlocks.ALUMINUM_MIXER.get())
                .catalyst(() -> CbcGcModBlocks.ALUMINUM_BASIN.get())
                .doubleItemIcon(CbcGcModBlocks.ALUMINUM_MIXER.get(), CbcGcModBlocks.ALUMINUM_BASIN.get())
                .emptyBackground(177, 103)
                .build(CbcGcRecipeTypes.ALUMINUM_MIXING_RL, CbcGcMixingCategory::new);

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
