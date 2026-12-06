package net.mcreator.cbcgc.create;

import com.simibubi.create.compat.jei.category.ProcessingViaFanCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Категория JEI для газовой закалки хлором (этап 3 цепочки бронепластины).
 *
 * <p>Без неё рецепты {@code cbc_gc:chlorine_quenching} не видны в JEI: у Create есть
 * категории только для своих типов обдува. Раскладку слотов и анимацию вентилятора
 * берём у Create ({@link ProcessingViaFanCategory}) — она уже рассчитана на «вход →
 * вентилятор → выход». Отличается только блок у сопла: вместо воды/лавы/огня —
 * непрозрачный куб хлора. Модель использует анимированный спрайт жидкости
 * {@code chlorine_still} из блочного атласа, а не отдельную статичную копию:
 * так цвет и кадры в JEI не расходятся с хлором в мире.
 */
public class CbcGcChlorineQuenchingCategory
        extends ProcessingViaFanCategory<CbcGcChlorineQuenchingRecipe> {

    public CbcGcChlorineQuenchingCategory(Info<CbcGcChlorineQuenchingRecipe> info) {
        super(info);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.cbc_gc.chlorine_quenching");
    }

    @Override
    protected void renderAttachedBlock(GuiGraphics graphics) {
        GuiGameElement.of(CbcGcPartialModels.CHLORINE_DISPLAY)
                .scale(24)
                .atLocal(0, 0, 2)
                .lighting(AnimatedKinetics.DEFAULT_LIGHTING)
                .render(graphics);
    }
}
