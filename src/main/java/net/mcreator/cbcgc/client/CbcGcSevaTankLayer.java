package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.mcreator.cbcgc.gasmask.CbcGcSevaSuit;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Баллон S.E.V.A. на спине игрока.
 *
 * <p>Копия {@code BacktankArmorLayer} Create: та же геометрия — модель блока
 * баллона, вал и вращающаяся шестерня, поднятые на тело модели игрока. У Create
 * баллон рисуется, когда он надет как нагрудник; наш живёт в curios-слоте спины и
 * рисуется, когда на игроке нагрудник S.E.V.A. и баллон в слоте.
 *
 * <p>Модель берётся незеритная (как и у самого блока): слот спины один на всех,
 * а различие видов с медным баллоном Create и так видно по цвету брони.
 */
public class CbcGcSevaTankLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public CbcGcSevaTankLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buffer, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.getPose() == Pose.SLEEPING) {
            return;
        }
        if (!entity.getItemBySlot(EquipmentSlot.CHEST).is(CbcGcModItems.SEVA_SUIT.get())) {
            return;
        }
        // curios синхронизирует слоты на клиент, поэтому стек читается напрямую.
        ItemStack tank = CbcGcSevaSuit.findTank(entity);
        if (tank.isEmpty()) {
            return;
        }

        M entityModel = getParentModel();
        if (!(entityModel instanceof HumanoidModel<?> model)) {
            return;
        }

        boolean hasGlint = tank.hasFoil();
        VertexConsumer vc = ItemRenderer.getFoilBuffer(buffer, Sheets.cutoutBlockSheet(), false, hasGlint);
        BlockState renderedState = CbcGcModBlocks.SEVA_TANK.get().defaultBlockState()
            .setValue(HorizontalKineticBlock.HORIZONTAL_FACING, Direction.SOUTH);
        SuperByteBuffer backtank = CachedBuffers.block(renderedState);
        SuperByteBuffer cogs = CachedBuffers.partial(AllPartialModels.NETHERITE_BACKTANK_COGS, renderedState);
        SuperByteBuffer nob = CachedBuffers.partial(AllPartialModels.NETHERITE_BACKTANK_SHAFT, renderedState);

        ms.pushPose();

        model.body.translateAndRotate(ms);
        // Приплюснуто относительно Create: модель глубиной 6 px (z 5..11) сжимается
        // до ~4 px и начинается сразу за спиной, поэтому баллон меньше выпирает.
        ms.translate(-1 / 2f, 10 / 16f, 0.71f);
        ms.scale(1, -1, -0.667f);

        backtank.disableDiffuse()
            .light(light)
            .renderInto(ms, vc);

        nob.disableDiffuse()
            .translate(0, -3f / 16, 0)
            .light(light)
            .renderInto(ms, vc);

        cogs.center()
            .rotateYDegrees(180)
            .uncenter()
            .translate(0, 6.5f / 16, 11f / 16)
            .rotate(AngleHelper.rad(2 * AnimationTickHolder.getRenderTime(entity.level()) % 360), Direction.EAST)
            .translate(0, -6.5f / 16, -11f / 16);

        cogs.disableDiffuse()
            .light(light)
            .renderInto(ms, vc);

        ms.popPose();
    }

    /**
     * Привязка слоя ко всем рендерерам с человеческой моделью: игрокам (обе кожи) и
     * монстрам. Вызывается на {@code EntityRenderersEvent.AddLayers} так же, как это
     * делает Create для своего баллона.
     */
    public static void registerOnAll(EntityRenderDispatcher renderManager) {
        for (EntityRenderer<? extends Player> renderer : renderManager.getSkinMap().values()) {
            registerOn(renderer);
        }
        for (EntityRenderer<?> renderer : ((com.simibubi.create.foundation.mixin.accessor
                .EntityRenderDispatcherAccessor) renderManager).create$getRenderers().values()) {
            registerOn(renderer);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void registerOn(EntityRenderer<?> entityRenderer) {
        if (!(entityRenderer instanceof LivingEntityRenderer<?, ?> livingRenderer)) {
            return;
        }
        if (!(livingRenderer.getModel() instanceof HumanoidModel)) {
            return;
        }
        CbcGcSevaTankLayer<?, ?> layer = new CbcGcSevaTankLayer<>(livingRenderer);
        livingRenderer.addLayer((CbcGcSevaTankLayer) layer);
    }
}
