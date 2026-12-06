package net.mcreator.cbcgc.create;

import com.simibubi.create.compat.jei.category.BasinCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedBlazeBurner;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Категория JEI для {@code cbc_gc:aluminum_mixing} с нашими чашей и миксером в анимации.
 *
 * <p>У Create есть готовая {@code MixingCategory}, но она жёстко зашита на
 * {@code AnimatedMixer}, а тот рисует {@code create:mechanical_mixer} и {@code create:basin}.
 * Свой вариант у Create не собирается без правок: конструктор {@code MixingCategory} и его
 * внутренний enum {@code MixingType} имеют package-private видимость, а {@code type} читается
 * в наследниках. Поэтому здесь прямой наследник {@link BasinCategory} - тот же базовый класс,
 * на котором построена сама {@code MixingCategory}.
 *
 * <p>Отличается ровно одним: полем {@link CbcGcAnimatedMixer} вместо {@code AnimatedMixer}.
 * Всё остальное - раскладка слотов, стрелки, подложка, тень, полоска нагрева и горелка - взято у
 * Create без правок, потому что сетка слотов уже рассчитана под их размер.
 *
 * <p>Второй параметр конструктора {@code BasinCategory} - {@code needsHeating}, то есть рисувать
 * ли полоску нагрева. У Create для смешивания он всегда {@code true} (у {@code MixingCategory}
 * это {@code type != AUTO_SHAPELESS}), так что и здесь {@code true}.
 */
public class CbcGcMixingCategory extends BasinCategory {

    private final CbcGcAnimatedMixer mixer = new CbcGcAnimatedMixer();
    private final AnimatedBlazeBurner heater = new AnimatedBlazeBurner();

    /**
     * Вызывается как {@code Factory} из {@code CreateRecipeCategory.Builder.build(...)}:
     * {@code .build(CbcGcRecipeTypes.ALUMINUM_MIXING_RL, CbcGcMixingCategory::new)}.
     */
    public CbcGcMixingCategory(Info<BasinRecipe> info) {
        super(info, true);
    }

    @Override
    public void draw(BasinRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        super.draw(recipe, recipeSlotsView, graphics, mouseX, mouseY);

        HeatCondition requiredHeat = recipe.getRequiredHeat();
        if (requiredHeat != HeatCondition.NONE)
            heater.withHeat(requiredHeat.visualizeAsBlazeBurner())
                .draw(graphics, getBackground().getWidth() / 2 + 3, 55);
        mixer.draw(graphics, getBackground().getWidth() / 2 + 3, 34);
    }
}
