package net.mcreator.cbcgc.fluid;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.compat.CbcGcCbcFluidShells;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Мгновенные реакции при контакте двух разлитых жидкостей.
 *
 * <p>Точка входа — случайный тик блока-жидкости: проверяются шесть соседей, и если пара есть
 * в {@link CbcGcReactionTable}, оба блока заменяются продуктом. Никакого глобального скана
 * мира нет, поэтому механика стоит ровно столько же, сколько уже существующий случайный тик.
 *
 * <p>Таблица отделена от реализации намеренно: правила можно проверять JUnit-тестом, а здесь
 * остаются только мир, звук и частицы.
 */
@EventBusSubscriber
public final class CbcGcInstantReactions {

    /** Сколько тиков идёт шипение и пар после нейтрализации. */
    private static final int STEAM_TICKS = 40;

    /** Шаг между порциями пара. */
    private static final int STEAM_STEP = 5;

    /** Не чаще одного хлорного облака на чанк в этот интервал. */
    private static final int CLOUD_COOLDOWN_TICKS = 40;

    /** Сколько живёт облако реакции. */
    private static final int CLOUD_DURATION = 300;

    /** Размер облака реакции в единицах CBC. */
    private static final int CLOUD_SIZE = 3;

    /** Время последнего облака по чанкам: не даёт большой луже создать сотни облаков. */
    private static final Map<ServerLevel, Map<Long, Long>> LAST_CLOUD = new HashMap<>();

    /**
     * Проверка соседей на случайном тике. Вызывается и боевыми веществами
     * ({@code CbcGcAgentBlock}), и обычными жидкостями, у которых включён случайный тик.
     *
     * @return {@code true}, если блок заменён продуктом реакции
     */
    public static boolean onRandomTick(ServerLevel level, BlockPos pos, BlockState state) {
        String key = CbcGcCwaFluids.agentKeyOf(state.getFluidState());
        if (!CbcGcReactionTable.isReactive(key)) {
            return false;
        }

        for (Direction direction : Direction.values()) {
            BlockPos other = pos.relative(direction);
            String otherKey = CbcGcCwaFluids.agentKeyOf(level.getFluidState(other));
            CbcGcReactionTable.Reaction reaction = CbcGcReactionTable.find(key, otherKey);
            if (reaction == null) {
                continue;
            }
            react(level, pos, other, reaction);
            return true;
        }
        return false;
    }

    private static void react(ServerLevel level, BlockPos first, BlockPos second,
                              CbcGcReactionTable.Reaction reaction) {
        BlockState firstState = level.getBlockState(first);
        BlockState secondState = level.getBlockState(second);

        // Пока шли проверки, сосед мог исчезнуть (например, его забрал другой тик). Второй
        // раз проверяем пару по фактическим состояниям, а не по тем, что были в начале.
        String firstKey = CbcGcCwaFluids.agentKeyOf(firstState.getFluidState());
        String secondKey = CbcGcCwaFluids.agentKeyOf(secondState.getFluidState());
        if (CbcGcReactionTable.find(firstKey, secondKey) != reaction) {
            return;
        }

        replace(level, first, firstState, reaction.productKey());
        replace(level, second, secondState, reaction.productKey());

        switch (reaction.kind()) {
            case NEUTRALIZE -> {
                hiss(level, first, 0.5F, 1.5F);
                steam(level, first);
                steam(level, second);
            }
            case DECONTAMINATE -> {
                // Токсичного облака нет: обеззараживание должно быть безопасным.
                hiss(level, first, 0.5F, 1.4F);
                hiss(level, second, 0.4F, 1.6F);
                bubbles(level, first);
            }
            case CHLORINE -> {
                hiss(level, first, 0.7F, 1.2F);
                steam(level, first);
                spawnChlorineCloud(level, first, second);
            }
        }
    }

    /**
     * Замена блока продуктом с сохранением уровня жидкости.
     *
     * <p>Уровень важен: если реакция задела текущий блок, а не источник, продукт тоже должен
     * быть текущим, иначе из двух блоков получилось бы больше вещества, чем было.
     */
    private static void replace(ServerLevel level, BlockPos pos, BlockState oldState, String productKey) {
        Block product = switch (productKey) {
            case "neutralized_acid" -> CbcGcModBlocks.NEUTRALIZED_ACID.get();
            case "salt_water" -> CbcGcModBlocks.SALT_WATER.get();
            default -> null;
        };
        if (product == null) {
            return;
        }

        BlockState productState = product.defaultBlockState();
        if (productState.hasProperty(LiquidBlock.LEVEL) && oldState.hasProperty(LiquidBlock.LEVEL)) {
            productState = productState.setValue(LiquidBlock.LEVEL,
                    oldState.getValue(LiquidBlock.LEVEL));
        }
        level.setBlock(pos, productState, Block.UPDATE_ALL);
    }

    /** Короткое шипение, как от воды на горячей поверхности. */
    private static void hiss(ServerLevel level, BlockPos pos, float volume, float pitch) {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, volume, pitch);
    }

    /**
     * Немного пара в течение пары секунд.
     *
     * <p>Порции идут через {@link CbcGcMod#queueServerWork(int, Runnable)}. Каждая проверяет,
     * что чанк ещё загружен: за две секунды мир может успеть выгрузиться, и трогать его
     * нельзя.
     */
    private static void steam(ServerLevel level, BlockPos pos) {
        BlockPos at = pos.immutable();
        puff(level, at, 8);

        for (int delay = STEAM_STEP; delay <= STEAM_TICKS; delay += STEAM_STEP) {
            int step = delay;
            CbcGcMod.queueServerWork(delay, () -> {
                if (!level.isLoaded(at)) {
                    return;
                }
                puff(level, at, 3);
                if (step == STEAM_TICKS / 2) {
                    level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
                            0.3F, 1.8F);
                }
            });
        }
    }

    private static void puff(ServerLevel level, BlockPos pos, int count) {
        level.sendParticles(ParticleTypes.CLOUD,
                pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D,
                count, 0.25D, 0.2D, 0.25D, 0.01D);
    }

    /** Пара пузырьков вместо пара: дегазация не должна выглядеть как кипение. */
    private static void bubbles(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.BUBBLE_POP,
                pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D,
                4, 0.25D, 0.1D, 0.25D, 0.01D);
    }

    /**
     * Хлорное облако. Если Create: Big Cannons нет, остаётся короткий токсичный выброс:
     * реакция не должна молча исчезать из-за отсутствия необязательного мода.
     */
    private static void spawnChlorineCloud(ServerLevel level, BlockPos first, BlockPos second) {
        if (!tryClaimCloud(level, first)) {
            return;
        }

        if (ModList.get().isLoaded(CbcGcCbcFluidShells.CBC_MODID)) {
            BlockPos cloudPos = cloudPos(level, first, second);
            CbcGcCbcFluidShells.spawnReactionCloud(level, cloudPos, "chlorine", CLOUD_SIZE,
                    CLOUD_DURATION);
            return;
        }

        CbcGcCwaFluids.Agent chlorine = CbcGcCwaFluids.agent("chlorine");
        if (chlorine == null) {
            return;
        }
        AABB box = new AABB(first.getX() - 4.0D, first.getY() - 1.0D, first.getZ() - 4.0D,
                first.getX() + 5.0D, first.getY() + 5.0D, first.getZ() + 5.0D);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box)) {
            CbcGcCwaFluids.apply(entity, chlorine, false, CbcGcCwaFluids.Exposure.VAPOR, 20);
        }
        level.sendParticles(ParticleTypes.WHITE_SMOKE,
                first.getX() + 0.5D, first.getY() + 1.0D, first.getZ() + 0.5D,
                20, 1.0D, 0.6D, 1.0D, 0.02D);
    }

    /** Облако ставится в воздух над реакцией, иначе оно оказалось бы внутри жидкости. */
    private static BlockPos cloudPos(ServerLevel level, BlockPos first, BlockPos second) {
        if (level.getBlockState(first.above()).isAir()) {
            return first.above();
        }
        if (level.getBlockState(second.above()).isAir()) {
            return second.above();
        }
        return first;
    }

    /** Не чаще одного облака на чанк за {@link #CLOUD_COOLDOWN_TICKS}. */
    private static boolean tryClaimCloud(ServerLevel level, BlockPos pos) {
        Map<Long, Long> perLevel = LAST_CLOUD.computeIfAbsent(level, key -> new HashMap<>());
        long chunk = ChunkPos.asLong(pos);
        long now = level.getGameTime();
        Long last = perLevel.get(chunk);
        if (last != null && now - last < CLOUD_COOLDOWN_TICKS) {
            return false;
        }
        perLevel.put(chunk, now);
        return true;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_CLOUD.clear();
    }

    private CbcGcInstantReactions() {
    }
}
