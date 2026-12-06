package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Стекло визора шлема S.E.V.A.
 *
 * <p>Слой брони рисуется {@code RenderType.armorCutoutNoCull}: это alpha test без
 * смешивания, поэтому полупрозрачных пикселей в атласе брони не бывает — альфа либо
 * 0, либо 255. Прозрачное стекло сделано отдельным слоем: текстура с настоящей
 * альфой и {@code RenderType.entityTranslucent} (смешивание включено, отсечение
 * выключено).
 *
 * <p>Геометрия — один прямоугольник в плоскости передней грани головы. Модель брони
 * раздута на 1 px, её лицо лежит на {@code z = -5}; стекло стоит на {@code z = -4.02},
 * то есть позади брони, но перед лицом ({@code z = -4}). Снаружи его видно ровно через
 * восьмиугольное отверстие визора в {@code seva_layer_1.png} — рамка шлема перекрывает
 * всё остальное.
 */
public class CbcGcSevaVisorLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation VISOR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("cbc_gc", "textures/models/armor/seva_visor.png");

    // Границы стекла в координатах модели головы (голова: x -4..4, y -8..0, z -4..4).
    // ВАЖНО: вершины кубов модели уже поделены на 16 (пиксель -> блок), а PoseStack
    // рендера работает в блоках, поэтому все константы тоже задаются в блоках.
    //
    // Отверстие визора в seva_layer_1 занимает x -3..3, y -6..-2. Стекло стоит на 1 px
    // позади лицевой грани брони (z = -4.02 против z = -5), поэтому при взгляде под углом
    // отверстие смещается относительно стекла и по краям была видна «дырка» в шлем.
    // Квад расширен на 2 px в каждую сторону — с запасом перекрывает отверстие даже при
    // максимальном параллаксе; лишнее всё равно скрыто непрозрачной бронёй. Границы
    // подрезаны по лицевой грани шлема (x -5..5, y -9..1), чтобы стекло не торчало
    // за силуэт.
    private static final float PX = 1f / 16f;
    private static final float X_MIN = -5.0f * PX;
    private static final float X_MAX = 5.0f * PX;
    private static final float Y_TOP = -9.0f * PX;
    private static final float Y_BOTTOM = 0.0f * PX;
    private static final float Z = -4.02f * PX;

    public CbcGcSevaVisorLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buffer, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) {
            return;
        }
        if (!entity.getItemBySlot(EquipmentSlot.HEAD).is(CbcGcModItems.SEVA_HELMET.get())) {
            return;
        }
        if (!(getParentModel() instanceof HumanoidModel<?> model) || !model.head.visible) {
            return;
        }

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(VISOR_TEXTURE));

        ms.pushPose();
        model.head.translateAndRotate(ms);
        PoseStack.Pose pose = ms.last();

        vertex(vc, pose, light, X_MIN, Y_TOP, 0f, 0f);
        vertex(vc, pose, light, X_MIN, Y_BOTTOM, 0f, 1f);
        vertex(vc, pose, light, X_MAX, Y_BOTTOM, 1f, 1f);
        vertex(vc, pose, light, X_MAX, Y_TOP, 1f, 0f);

        ms.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, int light,
                               float x, float y, float u, float v) {
        vc.addVertex(pose, x, y, Z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0f, 0f, -1f);
    }

    /**
     * Привязка к тем же рендерерам, что и баллон: игроки и гуманоидные монстры.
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
        CbcGcSevaVisorLayer<?, ?> layer = new CbcGcSevaVisorLayer<>(livingRenderer);
        livingRenderer.addLayer((CbcGcSevaVisorLayer) layer);
    }
}
