package net.mcreator.cbcgc.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.equipment.armor.BacktankBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Рендерер баллона S.E.V.A.: копия {@code BacktankRenderer} Create, только с нашим
 * типом блок-сущности.
 *
 * <p>Основную модель (цилиндр) рисует blockstate-модель {@code seva_tank.json},
 * которая ссылается на незеритный баллон Create. Здесь дорисовывается только
 * вращающаяся шестерня на передней грани — она крутится темпом вала.
 */
public class CbcGcSevaTankRenderer extends KineticBlockEntityRenderer<CbcGcSevaTankBlockEntity> {

    public CbcGcSevaTankRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(CbcGcSevaTankBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);

        BlockState blockState = be.getBlockState();
        var vertexConsumer = buffer.getBuffer(RenderType.solid());

        // Вал. Базовый KineticBlockEntityRenderer рисует его только когда Flywheel-
        // визуализация выключена; с Flywheel он молча выходит в самом начале, а своего
        // визуала у блока нет. Поэтому при включённой визуализации вал рисуем сами,
        // ровно один раз в каждом режиме.
        if (VisualizationManager.supportsVisualization(be.getLevel())) {
            SuperByteBuffer shaft = CachedBuffers.partial(
                AllPartialModels.NETHERITE_BACKTANK_SHAFT, blockState);
            KineticBlockEntityRenderer.renderRotatingBuffer(be, shaft, ms, vertexConsumer, light);
        }

        SuperByteBuffer cogs = CachedBuffers.partial(AllPartialModels.NETHERITE_BACKTANK_COGS, blockState);
        cogs.center()
            .rotateYDegrees(180 + AngleHelper.horizontalAngle(blockState.getValue(BacktankBlock.HORIZONTAL_FACING)))
            .uncenter()
            .translate(0, 6.5f / 16, 11f / 16)
            .rotate(AngleHelper.rad(be.getSpeed() / 4f
                * AnimationTickHolder.getRenderTime(be.getLevel()) % 360), Direction.EAST)
            .translate(0, -6.5f / 16, -11f / 16);
        cogs.light(light)
            .renderInto(ms, vertexConsumer);
    }

    @Override
    protected SuperByteBuffer getRotatedModel(CbcGcSevaTankBlockEntity be, BlockState state) {
        return CachedBuffers.partial(AllPartialModels.NETHERITE_BACKTANK_SHAFT, state);
    }
}
