package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.theme.Color;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.gasmask.CbcGcBacktankAir;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.CbcGcBacktankAirPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Плашшка остатка воздуха в баллоне: копия плашки Create {@code RemainingAirOverlay},
 * но читает наш payload, а не persistent data.
 *
 * <h2>Зачем своя</h2>
 * <p>У Create плашка привязана к медному водолазному шлему: она рисует
 * {@code VisualBacktankAir}, которое шлем пишет на клиенте. Наш баллон S.E.V.A. — не
 * нагрудник и не шлем Create, поэтому плашку рисуем сами — и в облаке газа (глаз в
 * воздухе, там плашка Create всё равно скрыта), и под водой в шлеме S.E.V.A.
 *
 * <h2>Где рисуется</h2>
 * <p>Там же, где у Create: справа от хотбара, над панелью брони. Иконка — сам баллон
 * из payload; текст — номинальные минуты:секунды запаса (единица воздуха Create —
 * секунда дыхания под водой; в облаке расход быстрее, число просто убывает быстрее).
 * Меньше минуты — красное мигание, как у Create.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID, value = Dist.CLIENT)
public final class CbcGcBacktankAirClient {

    private static final int X_OFFSET_FROM_CENTER = 90;
    private static final int Y_OFFSET_FROM_BOTTOM = 53;
    private static final int TEXT_X = 16;
    private static final int TEXT_Y = 5;
    private static final int LOW_AIR_SECONDS = 60;

    private static boolean active;
    private static int air;
    private static ItemStack tank = ItemStack.EMPTY;

    private CbcGcBacktankAirClient() {
    }

    public static void accept(CbcGcBacktankAirPayload payload) {
        active = payload.active();
        air = payload.air();
        tank = active ? payload.tank() : ItemStack.EMPTY;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.gameMode.getPlayerMode() == GameType.SPECTATOR) {
            return;
        }

        if (!active || tank.isEmpty()) {
            return;
        }

        var player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        // Под водой в медном шлеме Create сам показывает свою плашку по своим данным
        // (VisualBacktankAir). Дышать из двух баллонов одновременно нельзя, поэтому
        // когда его плашка активна, наша молчит.
        if (player.getPersistentData().contains("VisualBacktankAir")) {
            return;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();
        PoseStack poseStack = guiGraphics.pose();
        poseStack.pushPose();
        poseStack.translate(guiGraphics.guiWidth() / 2 + X_OFFSET_FROM_CENTER,
                guiGraphics.guiHeight() - Y_OFFSET_FROM_BOTTOM, 0);

        // Плашка показывает реальное время костюма, а не сырые единицы Create:
        // 900 единиц при расходе S.E.V.A. 1.5/с — это 10 минут, а не 15.
        int seconds = CbcGcBacktankAir.secondsForAir(air, milliPerTick(tank));
        Component text = Component.literal(StringUtil.formatTickDuration(
                seconds * 20, mc.level.tickRateManager().tickrate()));
        GuiGameElement.of(tank)
            .at(0, 0)
            .render(guiGraphics);
        int color = 0xFF_FFFFFF;
        if (seconds < LOW_AIR_SECONDS && seconds % 2 == 0) {
            color = Color.mixColors(0xFF_FF0000, color, Math.max(seconds / 60f, .25f));
        }
        guiGraphics.drawString(mc.font, text, TEXT_X, TEXT_Y, color);

        poseStack.popPose();
    }

    /**
     * Темп расхода для плашки: баллон S.E.V.A. — 1.5 воздуха/с, баллон Create в облаке
     * — 5/с. Под водой в медном шлеме плашку рисует сам Create, сюда этот случай не
     * доходит.
     */
    private static int milliPerTick(ItemStack tank) {
        return tank.is(CbcGcModItems.SEVA_TANK.get())
                ? CbcGcBacktankAir.SEVA_MILLI_PER_TICK
                : CbcGcBacktankAir.DIVING_MILLI_PER_TICK;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
        air = 0;
        tank = ItemStack.EMPTY;
    }
}
