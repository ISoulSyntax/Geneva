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
 * <p>Раз в несколько тиков подписчикам отправляются непустые ячейки вокруг них.
 * Пустой список тоже отправляется по расписанию — так клиент гарантированно
 * убирает кубы, когда газ рядом рассеялся.
 */
@EventBusSubscriber
public final class CbcGcGasDebugServer {

    /** Как часто отправлять обновление газовых ячеек. */
    private static final int SEND_INTERVAL_TICKS = 10;

    /**
     * Радиус выборки вокруг игрока.
     *
     * <p>192 блока — двенадцать чанков. Читаем уже существующее поле,
     * не расширяя активный радиус симуляции и не загружая чанки.
     */
    private static final double SEND_RADIUS = 192.0D;

    /** Потолок числа ячеек в одном пакете. Ближние ячейки имеют приоритет. */
    private static final int MAX_CELLS = 4096;

    private static int tick;
    private static final java.util.Map<ServerPlayer,Integer> subscriptions=new java.util.WeakHashMap<>();

    static void subscribe(ServerPlayer player,int generation) {
        if(generation==0)subscriptions.remove(player);
        else subscriptions.put(player,generation);
    }

    private CbcGcGasDebugServer() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tick % SEND_INTERVAL_TICKS != 0) {
            return;
        }

        MinecraftServer server = event.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            var generation=subscriptions.get(player);
            if(generation!=null)send(player,generation);
        }
    }

    private static void send(ServerPlayer player,int generation) {
        List<CbcGcGasDebugPayload.Cell> cells = CbcGcGasField.debugCells(
                player.serverLevel(), player.position(), SEND_RADIUS, MAX_CELLS);
        PacketDistributor.sendToPlayer(player, new CbcGcGasDebugPayload(generation,cells));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        tick = 0;
        subscriptions.clear();
    }
}
