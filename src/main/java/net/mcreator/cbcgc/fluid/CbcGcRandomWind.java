package net.mcreator.cbcgc.fluid;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Случайный ветер.
 *
 * <p>После включения командой каждые 2, 5, 10 или 30 минут (интервал выбирается заново
 * при каждом изменении) ветер меняет направление и силу. Сила выбирается по весам:
 * иногда штиль, чаще слабый/средний, реже сильный. Состояние не сохраняется между
 * перезапусками сервера — после рестарта ветер снова ручной.
 */
@EventBusSubscriber
public final class CbcGcRandomWind {

    /** Интервалы в тиках: 2, 5, 10 и 30 минут. */
    private static final int[] INTERVALS = {
            2 * 60 * 20,
            5 * 60 * 20,
            10 * 60 * 20,
            30 * 60 * 20
    };

    /** Восемь сторон света: south, southeast, east, northeast, north, northwest, west, southwest. */
    private static final double[] X = {0.0D, 1.0D, 1.0D, 1.0D, 0.0D, -1.0D, -1.0D, -1.0D};
    private static final double[] Z = {1.0D, 1.0D, 0.0D, -1.0D, -1.0D, -1.0D, 0.0D, 1.0D};

    private static final Map<ServerLevel, State> STATES = new HashMap<>();

    private CbcGcRandomWind() {
    }

    private static final class State {
        private long nextChangeTick;
    }

    public static boolean isEnabled(ServerLevel level) {
        return STATES.containsKey(level);
    }

    public static void enable(ServerLevel level) {
        State state = new State();
        STATES.put(level, state);
        changeNow(level, state);
    }

    public static void disable(ServerLevel level) {
        STATES.remove(level);
    }

    public static void clearAll() {
        STATES.clear();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (STATES.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (ServerLevel level : server.getAllLevels()) {
            State state = STATES.get(level);
            if (state == null) {
                continue;
            }
            if (level.getGameTime() >= state.nextChangeTick) {
                changeNow(level, state);
            }
        }
    }

    private static void changeNow(ServerLevel level, State state) {
        RandomSource random = level.getRandom();
        state.nextChangeTick = level.getGameTime()
                + INTERVALS[random.nextInt(INTERVALS.length)];

        double strength = pickStrength(random);
        if (strength <= 0.01D) {
            CbcGcWind.clear(level);
            return;
        }

        int direction = random.nextInt(8);
        CbcGcWind.set(level, X[direction], 0.0D, Z[direction], strength);
    }

    /**
     * Распределение силы: 18% штиль, 37% слабый (0.5–2), 30% средний (2–5),
     * 15% сильный (5–10).
     */
    private static double pickStrength(RandomSource random) {
        double roll = random.nextDouble();
        if (roll < 0.18D) {
            return 0.0D;
        }
        if (roll < 0.55D) {
            return 0.5D + random.nextDouble() * 1.5D;
        }
        if (roll < 0.85D) {
            return 2.0D + random.nextDouble() * 3.0D;
        }
        return 5.0D + random.nextDouble() * 5.0D;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        clearAll();
    }
}
