package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Рецепт закалки одним предметом — используется обдувом хлором (этап 3).
 *
 * <p>Полная копия {@code SplashingRecipe} Create по поведению, но со своим типом:
 * рецепт применяется не водой, а нашим {@link CbcGcChlorineQuenchingFanType}.
 */
public class CbcGcChlorineQuenchingRecipe extends StandardProcessingRecipe<SingleRecipeInput> {

    public CbcGcChlorineQuenchingRecipe(ProcessingRecipeParams params) {
        super(CbcGcRecipeTypes.CHLORINE_QUENCHING_INFO, params);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        if (input.isEmpty()) {
            return false;
        }
        return ingredients.getFirst().test(input.getItem(0));
    }

    @Override
    protected int getMaxInputCount() {
        return 1;
    }

    @Override
    protected int getMaxOutputCount() {
        return 1;
    }
}
