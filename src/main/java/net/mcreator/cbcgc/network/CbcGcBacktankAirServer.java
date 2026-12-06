package net.mcreator.cbcgc.network;

import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.mcreator.cbcgc.gasmask.CbcGcBacktankAir;
import net.mcreator.cbcgc.gasmask.CbcGcSevaSuit;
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
import java.util.Set;
import java.util.UUID;

/**
 * Серверная половина плашки остатка воздуха.
 *
 * <p>Отправляет клиенту остаток воздуха того баллона, из которого игрок реально дышит:
 * баллон S.E.V.A., если собран полный сет, иначе медный/незеритный баллон Create,
 * которым водолазный шлем дышит в облаке. Под водой в медном шлеме плашку рисует сам
 * Create ({@code RemainingAirOverlay} по своим persistent data), и этот сервер туда
 * не лезет — наши списания его не трогают.
 *
 * <p>Активность берётся из накопителя {@link CbcGcBacktankAir}: он помнит время
 * последнего списания. Скан облака приходит раз в десять тиков, поэтому запас
 * «недавности» — сорок тиков: плашка не мигает между сканами.
 */
@EventBusSubscriber
public final class CbcGcBacktankAirServer {

    private static final int SEND_INTERVAL_TICKS = 10;

    /** Сколько тиков после списания игрок всё ещё считается дышащим из баллона. */
    private static final int GRACE_TICKS = 40;

    private static final Set<UUID> ACTIVE = new HashSet<>();
    private static int tick;

    private CbcGcBacktankAirServer() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tick % SEND_INTERVAL_TICKS != 0) {
            return;
        }

        MinecraftServer server = event.getServer();
        long now = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();

            ItemStack tank = findBreathingTank(player, now);
            if (!tank.isEmpty()) {
                ACTIVE.add(id);
                PacketDistributor.sendToPlayer(player, new CbcGcBacktankAirPayload(
                        true, BacktankUtil.getAir(tank), tank));
            } else if (ACTIVE.remove(id)) {
                PacketDistributor.sendToPlayer(player, new CbcGcBacktankAirPayload(
                        false, 0, ItemStack.EMPTY));
            }
        }
    }

    /**
     * Баллон, из которого игрок дышит прямо сейчас: S.E.V.A. при полном сете, любой
     * баллон Create с воздухом — иначе. {@code EMPTY} — не дышит.
     */
    private static ItemStack findBreathingTank(ServerPlayer player, long now) {
        if (!CbcGcBacktankAir.usedRecently(player, now, GRACE_TICKS)) {
            return ItemStack.EMPTY;
        }

        if (CbcGcSevaSuit.isWearingFullSet(player)) {
            // Даже пустой: секунд пять плашки после «воздух кончился» честнее, чем
            // резкое исчезновение.
            return CbcGcSevaSuit.findTank(player);
        }

        var tanks = BacktankUtil.getAllWithAir(player);
        return tanks.isEmpty() ? ItemStack.EMPTY : tanks.getFirst();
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
