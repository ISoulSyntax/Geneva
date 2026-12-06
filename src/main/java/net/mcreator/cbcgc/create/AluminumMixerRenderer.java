package net.mcreator.cbcgc.create;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ванильный (без Flywheel) рендерер цинкового миксера.
 *
 * <p>Копия {@code MechanicalMixerRenderer}, но ког и венчик берутся из наших моделей с
 * непрозрачной текстурой. Нужен потому, что при выключенном Flywheel визуал не рисуется вовсе и
 * рендер полностью ложится на этот класс: если оставить {@code MechanicalMixerRenderer}, то в
 * таком режиме рисовались бы ванильные детали, не совпадающие с нашими.
 *
 * <p>Как и у Create, при включённом Flywheel класс выходит рано — визуал рисует то же самое.
 *
 * <p>Замедление в 6 раз здесь тоже приходит само из {@code AluminumMixerBlockEntity#getSpeed()}:
 * шестерёнка крутится через {@code standardKineticRotationTransform} → {@code getAngleForBe} →
 * {@code be.getSpeed()}, венчик — через {@code be.getRenderedHeadRotationSpeed(pt)}. Обе величины
 * уже поделены на {@code SLOWDOWN_FACTOR} в сущности, поэтому в рендерере никакой арифметики
 * нет и он совпадает с визуалом по скорости.
 */
public class AluminumMixerRenderer extends KineticBlockEntityRenderer<AluminumMixerBlockEntity> {

    public AluminumMixerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRenderOffScreen(AluminumMixerBlockEntity be) {
        return true;
    }

    @Override
    protected void renderSafe(AluminumMixerBlockEntity be, float partialTicks, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        if (VisualizationManager.supportsVisualization(be.getLevel())) {
            return;
        }

        BlockState blockState = be.getBlockState();
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());

        SuperByteBuffer cog = CachedBuffers.partial(CbcGcPartialModels.ALUMINUM_MIXER_COG, blockState);
        standardKineticRotationTransform(cog, be, light).renderInto(pose, solid);

        float headOffset = be.getRenderedHeadOffset(partialTicks);
        float headSpeed = be.getRenderedHeadRotationSpeed(partialTicks);
        float time = AnimationTickHolder.getRenderTime(be.getLevel());
        float headAngle = (time * headSpeed * 6 / 10) % 360 / 180 * (float) Math.PI;

        SuperByteBuffer pole = CachedBuffers.partial(AllPartialModels.MECHANICAL_MIXER_POLE, blockState);
        pole.translate(0, -headOffset, 0).light(light).renderInto(pose, solid);

        VertexConsumer cutout = buffers.getBuffer(RenderType.cutoutMipped());
        SuperByteBuffer head = CachedBuffers.partial(CbcGcPartialModels.ALUMINUM_MIXER_HEAD, blockState);
        head.rotateCentered(headAngle, Direction.UP)
                .translate(0, -headOffset, 0)
                .light(light)
                .renderInto(pose, cutout);
    }
}
