package net.mcreator.cbcgc.fluid;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Ветер в газовом поле.
 *
 * <p>Ветер — это направление и сила адвекции: он не «толкает» игрока и не двигает
 * предметы, а переносит газ в выбранную сторону. Состояние задаётся командой
 * {@code /cbc_gc wind set ...} и живёт только до перезапуска сервера.
 *
 * <p>Сила ограничена сверху, чтобы суммарный поток за один проход не превышал
 * концентрацию ячейки: иначе газ появлялся бы из воздуха.
 */
public final class CbcGcWind {

    /** Максимальная сила, которую принимает команда. */
    public static final double MAX_STRENGTH = 10.0D;

    /** Ветер без движения. */
    public static final Wind CALM = new Wind(Vec3.ZERO, 0.0D);

    private static final String[] DIRECTIONS = {
            "south", "southeast", "east", "northeast",
            "north", "northwest", "west", "southwest"
    };

    private static final Map<ServerLevel, Wind> WINDS = new HashMap<>();

    /**
     * @param direction единичный вектор направления
     * @param strength  сила адвекции, 0..{@link #MAX_STRENGTH}
     */
    public record Wind(Vec3 direction, double strength) {

        public boolean isCalm() {
            return strength <= 1.0E-4D || direction.lengthSqr() <= 1.0E-8D;
        }

        public String directionKey() {
            return CbcGcWind.directionKey(direction);
        }
    }

    /**
     * Имя стороны света по вектору: south, southeast, east, ... или calm.
     *
     * <p>В Minecraft +Z — юг, +X — восток. Угол считается от юга по часовой стрелке,
     * поэтому 0° = south, 90° = east, 180° = north, 270° = west.
     */
    public static String directionKey(Vec3 direction) {
        if (direction == null || direction.lengthSqr() <= 1.0E-8D) {
            return "calm";
        }
        double angle = Math.toDegrees(Math.atan2(direction.x, direction.z));
        int sector = (int) Math.round(angle / 45.0D) & 7;
        return DIRECTIONS[sector];
    }

    public static Wind get(ServerLevel level) {
        return WINDS.getOrDefault(level, CALM);
    }

    /**
     * Задать ветер. Направление нормализуется; нулевое направление или нулевая сила
     * очищают ветер.
     */
    public static Wind set(ServerLevel level, double x, double y, double z, double strength) {
        Vec3 vector = new Vec3(x, y, z);
        if (vector.lengthSqr() <= 1.0E-8D || strength <= 0.0D) {
            clear(level);
            return CALM;
        }
        double clamped = Math.min(MAX_STRENGTH, strength);
        Wind wind = new Wind(vector.normalize(), clamped);
        WINDS.put(level, wind);
        return wind;
    }

    public static void clear(ServerLevel level) {
        WINDS.remove(level);
    }

    public static void clearAll() {
        WINDS.clear();
    }

    private CbcGcWind() {
    }
}
