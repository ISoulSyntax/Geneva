package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;

/**
 * Рецепт смешивания для {@link AluminumBasinBlockEntity}.
 *
 * <p>Отличается от {@code create:mixing} только числом допустимых жидких слотов: 4 вместо 2.
 * Всё остальное (сопоставление по ингредиентам, выдача результата, тепло, длительность)
 * наследуется от Create без изменений, поэтому рецепты ведут себя точно так же, как обычные.
 */
public class AluminumMixingRecipe extends BasinRecipe {

    /** Сколько разных жидкостей можно положить в чашу за одну операцию. */
    public static final int MAX_FLUID_INPUTS = 4;

    /** Сколько разных жидкостей может вернуться в чашу. */
    public static final int MAX_FLUID_OUTPUTS = 4;

    public AluminumMixingRecipe(ProcessingRecipeParams params) {
        super(CbcGcRecipeTypes.ALUMINUM_MIXING_INFO, params);
    }

    @Override
    protected int getMaxFluidInputCount() {
        return MAX_FLUID_INPUTS;
    }

    @Override
    protected int getMaxFluidOutputCount() {
        return MAX_FLUID_OUTPUTS;
    }
}
