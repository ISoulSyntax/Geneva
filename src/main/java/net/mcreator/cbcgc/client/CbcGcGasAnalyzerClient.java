package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcGasAnalyzerPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Клиентская плашка пассивного газоанализатора.
 *
 * <p>Предмет не нужно держать в руке: пока он лежит в инвентаре, сервер присылает список
 * обнаруженных веществ, а клиент рисует маленькую полупрозрачную чёрную панель в левом
 * верхнем углу. При появлении нового вещества играется короткий писк.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID, value = Dist.CLIENT)
public final class CbcGcGasAnalyzerClient {

    private static final int PANEL_X = 6;
    private static final int PANEL_Y = 6;
    private static final int LINE_HEIGHT = 10;
    private static final int PADDING = 4;

    private static boolean active;
    private static List<Component> lines = List.of();
    private static final Set<String> previousAgents = new HashSet<>();

    private CbcGcGasAnalyzerClient() {
    }

    public static void accept(CbcGcGasAnalyzerPayload payload) {
        active = payload.active();
        if (!active) {
            previousAgents.clear();
            lines = List.of();
            return;
        }

        List<String> agents = payload.agents();
        boolean newDetection = agents.stream().anyMatch(agent -> !previousAgents.contains(agent));
        previousAgents.clear();
        previousAgents.addAll(agents);
        if (newDetection && !agents.isEmpty()) {
            beep();
        }

        List<Component> next = new ArrayList<>(agents.size() + 1);
        next.add(Component.translatable("message.cbc_gc.gas_analyzer.hud_header",
                        payload.radius())
                .withStyle(ChatFormatting.AQUA));
        if (agents.isEmpty()) {
            next.add(Component.translatable("message.cbc_gc.gas_analyzer.clear"));
        } else {
            for (String agent : agents) {
                next.add(Component.translatable("message.cbc_gc.gas_analyzer.detected",
                        Component.translatable("gas.cbc_gc." + agent)));
            }
        }
        lines = next;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!active || lines.isEmpty()) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;

        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        int height = PADDING * 2 + LINE_HEIGHT * lines.size();
        int right = PANEL_X + width + PADDING * 2;

        // Полупрозрачная чёрная плашка с тонкой светлой рамкой.
        graphics.fill(PANEL_X, PANEL_Y, right, PANEL_Y + height, 0xA0000000);
        graphics.fill(PANEL_X, PANEL_Y, right, PANEL_Y + 1, 0x407FFFD4);

        int y = PANEL_Y + PADDING;
        for (int i = 0; i < lines.size(); i++) {
            int color = i == 0 ? 0xFF7FFFD4 : 0xFFE6E6E6;
            graphics.drawString(font, lines.get(i), PANEL_X + PADDING, y, color, true);
            y += LINE_HEIGHT;
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
        lines = List.of();
        previousAgents.clear();
    }

    private static void beep() {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.5F, 1.8F);
        }
    }
}
