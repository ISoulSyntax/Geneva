package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcGasDebugPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Клиентская отрисовка газа: постоянные полупрозрачные кубы без рёбер.
 *
 * <p>Сервер присылает непустые ячейки вокруг игрока; клиент рисует каждую ячейку
 * полупрозрачным кубом цвета вещества. Яркость и непрозрачность растут с концентрацией.
 * F10 переключает только этот старый кубический слой на клиенте.
 * Данные ячеек, новые декоративные частицы и серверное воздействие не меняются.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID, value = Dist.CLIENT)
public final class CbcGcGasDebugClient {

    private static final List<CbcGcGasDebugPayload.Cell> CELLS = new ArrayList<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static net.minecraft.client.player.LocalPlayer viewer;
    private static int generation;
    private static boolean subscribed;
    private static final net.minecraft.client.KeyMapping TOGGLE_BLOCKS=new net.minecraft.client.KeyMapping(
            "key.cbc_gc.toggle_legacy_fog_blocks",
            net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME,
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            org.lwjgl.glfw.GLFW.GLFW_KEY_F10,"key.categories.cbc_gc");

    public static void registerKeys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_BLOCKS);
    }

    @SubscribeEvent
    public static void keys(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        while(TOGGLE_BLOCKS.consumeClick()) {
            if(mc.level==null || mc.player==null || mc.screen!=null)continue;
            boolean visible=net.mcreator.cbcgc.config.CbcGcFogClientConfig.toggleLegacyBlocks();
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    visible?"message.cbc_gc.legacy_fog_blocks.shown":"message.cbc_gc.legacy_fog_blocks.hidden"),true);
        }
        if(mc.level==null || mc.player==null || mc.getConnection()==null)return;
        boolean enabled=net.mcreator.cbcgc.config.CbcGcFogClientConfig.legacyBlocksVisible();
        if(mc.level==world && mc.player==viewer && enabled==subscribed)return;
        CELLS.clear();
        world=mc.level;viewer=mc.player;subscribed=enabled;
        if(++generation==0)generation++;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new net.mcreator.cbcgc.network.CbcGcOverlaySubscription(enabled?generation:0));
    }

    private CbcGcGasDebugClient() {
    }

    /** Вызывается из общего сетевого обработчика на клиенте. */
    public static void accept(CbcGcGasDebugPayload payload) {
        if(!subscribed || payload.generation()!=generation || Minecraft.getInstance().level!=world)return;
        CELLS.clear();
        CELLS.addAll(payload.cells());
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (!net.mcreator.cbcgc.config.CbcGcFogClientConfig.legacyBlocksVisible()
                || Minecraft.getInstance().level!=world || CELLS.isEmpty()
                || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || CbcGcShaderCompat.shadowPass()) {
            return;
        }

        PoseStackBinder.bind(event, CELLS);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        // При выходе сервер уже не пришлёт обновление; сбрасываем локальное состояние.
        world=null;viewer=null;subscribed=false;
        CELLS.clear();
    }

    /**
     * Вынесено отдельно, чтобы отрисовка не разрасталась в обработчике события.
     */
    private static final class PoseStackBinder {

        private static void bind(RenderLevelStageEvent event,
                                 List<CbcGcGasDebugPayload.Cell> cells) {
            var pose = event.getPoseStack();
            Vec3 camera = event.getCamera().getPosition();
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);

            MultiBufferSource.BufferSource buffers =
                    Minecraft.getInstance().renderBuffers().bufferSource();
            Matrix4f matrix = pose.last().pose();

            VertexConsumer fill = buffers.getBuffer(RenderType.debugQuads());
            for (CbcGcGasDebugPayload.Cell cell : cells) {
                AABB box = box(cell);
                if(!event.getFrustum().isVisible(box))continue;
                int color = cell.color();
                float brightness = 0.55F + 0.45F * Math.min(1.0F, cell.concentration());
                float red = ((color >> 16) & 0xFF) / 255.0F * brightness;
                float green = ((color >> 8) & 0xFF) / 255.0F * brightness;
                float blue = (color & 0xFF) / 255.0F * brightness;
                // Чем гуще газ, тем заметнее заливка, но она всегда остаётся полупрозрачной.
                float alpha = 0.08F + 0.16F * Math.min(1.0F, cell.concentration());

                fillBox(fill, matrix, box, red, green, blue, alpha);
            }
            buffers.endBatch(RenderType.debugQuads());
            pose.popPose();
        }

        private static AABB box(CbcGcGasDebugPayload.Cell cell) {
            return new AABB(
                    cell.x(), cell.y(), cell.z(),
                    cell.x() + cell.size(), cell.y() + cell.size(), cell.z() + cell.size());
        }

        /** Шесть граней куба: у debugQuads режим QUADS и отключённый backface culling. */
        private static void fillBox(VertexConsumer consumer, Matrix4f matrix, AABB box,
                                    float red, float green, float blue, float alpha) {
            float x0 = (float) box.minX;
            float y0 = (float) box.minY;
            float z0 = (float) box.minZ;
            float x1 = (float) box.maxX;
            float y1 = (float) box.maxY;
            float z1 = (float) box.maxZ;

            quad(consumer, matrix, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1,
                    red, green, blue, alpha);
            quad(consumer, matrix, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
                    red, green, blue, alpha);
            quad(consumer, matrix, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0,
                    red, green, blue, alpha);
            quad(consumer, matrix, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1,
                    red, green, blue, alpha);
            quad(consumer, matrix, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0,
                    red, green, blue, alpha);
            quad(consumer, matrix, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1,
                    red, green, blue, alpha);
        }

        private static void quad(VertexConsumer consumer, Matrix4f matrix,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 float x4, float y4, float z4,
                                 float red, float green, float blue, float alpha) {
            consumer.addVertex(matrix, x1, y1, z1).setColor(red, green, blue, alpha);
            consumer.addVertex(matrix, x2, y2, z2).setColor(red, green, blue, alpha);
            consumer.addVertex(matrix, x3, y3, z3).setColor(red, green, blue, alpha);
            consumer.addVertex(matrix, x4, y4, z4).setColor(red, green, blue, alpha);
        }

        private PoseStackBinder() {
        }
    }
}
