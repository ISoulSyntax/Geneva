package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.OrientedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.function.Consumer;

/**
 * Flywheel-визуал цинкового миксера.
 *
 * <p>Копия {@code MixerVisual} Create, но вместо {@code AllPartialModels.SHAFTLESS_COGWHEEL} и
 * {@code AllPartialModels.MECHANICAL_MIXER_HEAD} используются наши модели с непрозрачной
 * текстурой. Ванильный {@code MechanicalMixerRenderer} при включённом Flywheel всё равно
 * выходит рано по {@code VisualizationManager.supportsVisualization}, так что без своего визуала
 * цинковая шестерёнка и венчик просто не рисовались бы.
 *
 * <p>Вал оставлен от Create ({@code MECHANICAL_MIXER_POLE}): это ровно тот же металлический
 * стержень, и на вид он устраивает — переделывать его незачем.
 *
 * <p>Анимация, скорости и освещение побайтово повторяют {@code MixerVisual}: тот же
 * {@code getRenderedHeadOffset}, тот же множитель {@code 2 * 6} на скорость головки. Замедление
 * в 6 раз приходит само из {@code AluminumMixerBlockEntity#getSpeed()}, поэтому здесь ничего
 * дублировать не нужно: и шестерёнка, и венчик замедляются одинаково и в этом визуале, и в
 * ванильном {@link AluminumMixerRenderer}.
 */
public class AluminumMixerVisual extends SingleAxisRotatingVisual<AluminumMixerBlockEntity>
        implements SimpleDynamicVisual {

    private final RotatingInstance mixerHead;
    private final OrientedInstance mixerPole;
    private final AluminumMixerBlockEntity mixer;

    public AluminumMixerVisual(VisualizationContext context, AluminumMixerBlockEntity be, float partialTicks) {
        super(context, be, partialTicks, Models.partial(CbcGcPartialModels.ALUMINUM_MIXER_COG));
        this.mixer = be;
        this.mixerHead = (RotatingInstance) instancerProvider()
                .instancer(AllInstanceTypes.ROTATING, Models.partial(CbcGcPartialModels.ALUMINUM_MIXER_HEAD))
                .createInstance();
        this.mixerHead.setRotationAxis(Direction.Axis.Y);
        this.mixerPole = (OrientedInstance) instancerProvider()
                .instancer(InstanceTypes.ORIENTED, Models.partial(com.simibubi.create.AllPartialModels.MECHANICAL_MIXER_POLE))
                .createInstance();
        animate(partialTicks);
    }

    @Override
    public void beginFrame(DynamicVisual.Context context) {
        animate(context.partialTick());
    }

    private void animate(float partialTicks) {
        float headOffset = mixer.getRenderedHeadOffset(partialTicks);
        transformPole(headOffset);
        transformHead(headOffset, partialTicks);
    }

    private void transformHead(float headOffset, float partialTicks) {
        float speed = mixer.getRenderedHeadRotationSpeed(partialTicks);
        mixerHead.setPosition(getVisualPosition());
        mixerHead.nudge(0, -headOffset, 0);
        mixerHead.setRotationalSpeed(speed * 2 * 6);
        mixerHead.setChanged();
    }

    private void transformPole(float headOffset) {
        mixerPole.position(getVisualPosition());
        mixerPole.translatePosition(0, -headOffset, 0);
        mixerPole.setChanged();
    }

    @Override
    public void updateLight(float partialTicks) {
        super.updateLight(partialTicks);
        BlockPos below = pos.below();
        relight(below, mixerHead);
        relight(mixerPole);
    }

    @Override
    protected void _delete() {
        super._delete();
        mixerHead.delete();
        mixerPole.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        super.collectCrumblingInstances(consumer);
        consumer.accept(mixerHead);
        consumer.accept(mixerPole);
    }
}
