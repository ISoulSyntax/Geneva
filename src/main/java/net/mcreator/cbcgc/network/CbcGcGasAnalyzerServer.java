package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcGasAnalyzerItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Серверная часть пассивного газоанализатора.
 *
 * <p>Пока предмет лежит в инвентаре игрока, раз в полсекунды ему отправляется список
 * обнаруженных веществ. Как только предмет убран, уходит пустой пакет и плашка на клиенте
 * скрывается. Количества не передаются — только наличие.
 */
@EventBusSubscriber
public final class CbcGcGasAnalyzerServer {

    private static final int SEND_INTERVAL_TICKS = 10;
    private static final int MAX_AGENTS = 6;

    private static final Set<UUID> ACTIVE = new HashSet<>();
    private static int tick;

    private CbcGcGasAnalyzerServer() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tick % SEND_INTERVAL_TICKS != 0) {
            return;
        }

        MinecraftServer server = event.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            int radius = analyzerRadius(player);
            UUID id = player.getUUID();

            if (radius <= 0) {
                if (ACTIVE.remove(id)) {
                    PacketDistributor.sendToPlayer(player,
                            new CbcGcGasAnalyzerPayload(false, 0, List.of()));
                }
                continue;
            }

            ACTIVE.add(id);
            List<String> agents = CbcGcGasField.detectAgents(
                    player.serverLevel(), player.position(), radius,
                    CbcGcConfig.gasParticleThreshold(), MAX_AGENTS);
            PacketDistributor.sendToPlayer(player,
                    new CbcGcGasAnalyzerPayload(true, radius, agents));
        }
    }

    /**
     * Максимальный радиус среди анализаторов в инвентаре; 0 — предмета нет.
     *
     * <p>Шлем S.E.V.A. считается тоже: анализатор у него встроенный, и радиус хранится
     * тем же компонентом на стеке шлема.
     */
    private static int analyzerRadius(ServerPlayer player) {
        int best = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(CbcGcModItems.GAS_ANALYZER.get())) {
                best = Math.max(best, CbcGcGasAnalyzerItem.radiusOf(stack));
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && offhand.is(CbcGcModItems.GAS_ANALYZER.get())) {
            best = Math.max(best, CbcGcGasAnalyzerItem.radiusOf(offhand));
        }
        ItemStack helmet = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (!helmet.isEmpty() && helmet.is(CbcGcModItems.SEVA_HELMET.get())) {
            best = Math.max(best, CbcGcGasAnalyzerItem.radiusOf(helmet));
        }
        return best;
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        tick = 0;
    }
}
