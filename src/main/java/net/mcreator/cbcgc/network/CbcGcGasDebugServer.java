package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Серверная часть постоянной отрисовки газа.
 *
 * <p>Раз в несколько тиков каждому игроку отправляются непустые ячейки вокруг него.
 * Отдельного включения больше нет: газ — часть мира, и его видно всем так же, как дым
 * или воду. Пустой список тоже отправляется по расписанию — так клиент гарантированно
 * убирает кубы, когда газ рядом рассеялся.
 */
@EventBusSubscriber
public final class CbcGcGasDebugServer {

    /** Как часто отправлять обновление газовых ячеек. */
    private static final int SEND_INTERVAL_TICKS = 10;

    /**
     * Радиус выборки вокруг игрока.
     *
     * <p>96 блоков — шесть чанков: газ в поле живёт в радиусе {@code activeRadiusChunks}
     * (по умолчанию тоже шесть), поэтому игрок видит всё облако, которое вообще может
     * быть рядом, а не только два ближних чанка.
     */
    private static final double SEND_RADIUS = 96.0D;

    /** Потолок числа ячеек в одном пакете. Ближние ячейки имеют приоритет. */
    private static final int MAX_CELLS = 2048;

    private static int tick;

    private CbcGcGasDebugServer() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tick % SEND_INTERVAL_TICKS != 0) {
            return;
        }

        MinecraftServer server = event.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            send(player);
        }
    }

    private static void send(ServerPlayer player) {
        List<CbcGcGasDebugPayload.Cell> cells = CbcGcGasField.debugCells(
                player.serverLevel(), player.position(), SEND_RADIUS, MAX_CELLS);
        PacketDistributor.sendToPlayer(player, new CbcGcGasDebugPayload(cells));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        tick = 0;
    }
}
