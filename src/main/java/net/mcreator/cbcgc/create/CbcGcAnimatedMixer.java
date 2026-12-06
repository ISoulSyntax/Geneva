package net.mcreator.cbcgc.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.mcreator.cbcgc.init.CbcGcModBlocks;

/**
 * Анимация нашего миксера над нашей чашей для рецептов в JEI.
 *
 * <p>Копия {@code AnimatedMixer} Create, но вместо её блоков и моделей рисуются наши:
 * {@code AllBlocks.MECHANICAL_MIXER} → {@code cbc_gc:aluminum_mixer},
 * {@code AllBlocks.BASIN} → {@code cbc_gc:aluminum_basin},
 * {@code SHAFTLESS_COGWHEEL} → {@link CbcGcPartialModels#ALUMINUM_MIXER_COG},
 * {@code MECHANICAL_MIXER_HEAD} → {@link CbcGcPartialModels#ALUMINUM_MIXER_HEAD}.
 * Геометрия, порядок отрисовки, углы поворота, ракурс и масштаб оставлены ровно как в Create:
 * они подобраны под размер фона категории, и менять их не нужно.
 *
 * <p>Вал оставлен от Create ({@code MECHANICAL_MIXER_POLE}) - такой же, как в
 * {@link AluminumMixerVisual}: это просто стержень, одинаковый у обоих миксеров, и своя модель
 * для него ничего бы не добавила.
 *
 * <p>Класс клиентский: он держит {@link PartialModel}, который существует только на клиенте.
 * Создаётся исключительно из JEI-плагина, а тот живёт только на клиенте.
 */
public class CbcGcAnimatedMixer extends AnimatedKinetics {

    /**
     * Наша шестерёнка вместо ванильной. Метод у Create {@code protected} и перекрывается
     * именно здесь - он и читается в {@link #draw}.
     */
    @Override
    protected PartialModel cogwheel() {
        return CbcGcPartialModels.ALUMINUM_MIXER_COG;
    }

    @Override
    public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
        PoseStack matrixStack = graphics.pose();
        matrixStack.pushPose();
        matrixStack.translate(xOffset, yOffset, 200);
        matrixStack.mulPose(Axis.XP.rotationDegrees(-15.5f));
        matrixStack.mulPose(Axis.YP.rotationDegrees(22.5f));
        int scale = 23;

        blockElement(cogwheel())
            .rotateBlock(0, getCurrentAngle() * 2, 0)
            .atLocal(0, 0, 0)
            .scale(scale)
            .render(graphics);

        blockElement(CbcGcModBlocks.ALUMINUM_MIXER.get().defaultBlockState())
            .atLocal(0, 0, 0)
            .scale(scale)
            .render(graphics);

        float animation = ((Mth.sin(AnimationTickHolder.getRenderTime() / 32f) + 1) / 5) + .5f;

        blockElement(AllPartialModels.MECHANICAL_MIXER_POLE)
            .atLocal(0, animation, 0)
            .scale(scale)
            .render(graphics);

        blockElement(CbcGcPartialModels.ALUMINUM_MIXER_HEAD)
            .rotateBlock(0, getCurrentAngle() * 4, 0)
            .atLocal(0, animation, 0)
            .scale(scale)
            .render(graphics);

        blockElement(CbcGcModBlocks.ALUMINUM_BASIN.get().defaultBlockState())
            .atLocal(0, 1.65, 0)
            .scale(scale)
            .render(graphics);

        matrixStack.popPose();
    }
}
