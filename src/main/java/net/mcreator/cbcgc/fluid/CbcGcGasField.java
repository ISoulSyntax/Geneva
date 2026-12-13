package net.mcreator.cbcgc.fluid;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.create.AluminumMixerBlockEntity;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids.Agent;
import net.mcreator.cbcgc.network.CbcGcGasDebugPayload;
import net.mcreator.cbcgc.particle.CbcGcVaporParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mcreator.cbcgc.bio.CbcGcBioSpace;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Разреженное газовое поле вместо «один слой пара над блоком».
 *
 * <h2>Почему это и реалистичнее, и дешевле</h2>
 * <p>Старая модель ставила пар ровно над источником и раздавала дозу лучом до ближайшего
 * источника. Из-за этого газ не растекался, не копился в низинах и не заполнял комнату:
 * один блок между игроком и лужей полностью обрывал дозу, даже если весь объём уже был
 * отравлен. Кроме того, каждый игрок обходил свой куб блоков.
 *
 * <p>Здесь газ — свойство мира, а не запрос «что рядом с игроком». Мир разбит на ячейки
 * {@code cellSize} блоков; хранятся только непустые ячейки. Газ диффундирует в шесть
 * соседей, тяжёлые вещества идут вниз, лёгкие — вверх, стены и крыша перенос блокируют.
 * Доза считается по концентрации в ячейке, где находится торс, а дым рисуется по тем же
 * ячейкам.
 *
 * <h2>Почему это не лагает</h2>
 * <ul>
 *   <li>обновляются только чанки в радиусе {@code activeRadiusChunks} от игроков;</li>
 *   <li>обходятся только непустые ячейки, а не все блоки;</li>
 *   <li>жёсткий бюджет {@code maxActiveCellsPerLevel} на один проход;</li>
 *   <li>частота обновления — главный регулятор нагрузки, см. {@code updateIntervalTicks};</li>
 *   <li>источники жидкости регистрируются при установке/удалении и один раз при первом
 *       появлении чанка рядом с игроком, поэтому поиск «где лужи» не идёт каждый тик.</li>
 * </ul>
 *
 * <h2>Что не сохраняется</h2>
 * <p>Поле живёт только в памяти сервера. При выгрузке чанка его газ исчезает, при остановке
 * сервера исчезает всё. Для боевого газа это нормально: он и должен рассеяться, а
 * сохранение десятков тысяч ячеек в мир только раздувало бы сейв.
 */
@EventBusSubscriber
public final class CbcGcGasField {

    /** Высветление цвета дыма к белому, как в старом визуальном проходе. */
    private static final int COLOR_WHITENING = 55;

    /** Максимум частиц на одну ячейку за проход — защита от «стены дыма». */
    private static final int MAX_PARTICLES_PER_CELL = 8;

    /** Как часто глобально распадается газ, в том числе в неактивных чанках и без игроков. */
    private static final int CLEANUP_INTERVAL_TICKS = 40;

    /** Сколько тиков после последнего выброса ячейка считается «свежей». */
    private static final int SEALED_GRACE_TICKS = 40;

    /** Ограничение накопленного времени распада за один проход очистки. */
    private static final int MAX_CLEANUP_ELAPSED_TICKS = 600;

    /**
     * Максимум ячеек, из которых за проход испускаются частицы.
     *
     * <p>При {@code cellSize = 1} газовое облако может занимать тысячи блоков. Отправлять
     * частицы из каждой ячейки — это тысячи пакетов; бюджет оставляет плотность разумной.
     */
    private static final int MAX_PARTICLE_CELLS = 512;

    /** Поля по мирам. */
    private static final Map<ServerLevel, LevelGas> LEVELS = new HashMap<>();

    private CbcGcGasField() {
    }

    // ---------------------------------------------------------------------------------
    // Tick
    // ---------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!CbcGcConfig.gasFieldEnabled()) {
            return;
        }

        MinecraftServer server = event.getServer();
        long time = server.getTickCount();
        int updateInterval = CbcGcConfig.gasUpdateIntervalTicks();
        int exposureInterval = CbcGcConfig.gasExposureIntervalTicks();
        int particleInterval = CbcGcConfig.gasParticleIntervalTicks();

        boolean update = time % updateInterval == 0;
        boolean expose = time % exposureInterval == 0;
        boolean particles = time % particleInterval == 0;
        boolean cleanup = time % CLEANUP_INTERVAL_TICKS == 0;
        if (!update && !expose && !particles && !cleanup) {
            return;
        }

        for (ServerLevel level : server.getAllLevels()) {
            // Газ обязан исчезать и без игроков: иначе закрытая комната или выгруженный
            // игрок оставляют вечную лужу концентрации. Чистка идёт по всем ячейкам
            // измерения, но с ограничением накопленного времени.
            LevelGas existing = LEVELS.get(level);
            if (existing != null && cleanup) {
                cleanupStaleGas(level, existing);
            }

            List<ServerPlayer> players = level.players();
            if (players.isEmpty()) {
                continue;
            }

            LevelGas gas = LEVELS.computeIfAbsent(level, key -> new LevelGas());
            syncCellSize(gas);

            LongOpenHashSet activeSet = activeChunks(players, CbcGcConfig.gasActiveRadiusChunks());
            List<Long> active = sortedByDistance(activeSet, players);

            if (update) {
                for (long chunkKey : active) {
                    discoverChunk(level, gas, chunkKey);
                }
                emit(level, gas, active);
                diffuse(level, gas, active, activeSet);
            }
            if (expose) {
                expose(level, gas, players, exposureInterval);
            }
            if (particles) {
                particles(level, gas, players);
            }
        }
    }

    /**
     * Глобальный распад: работает и в неактивных чанках, и без игроков.
     *
     * <p>Обычная диффузия обновляет только чанки вокруг игроков. Из-за этого газ,
     * запертый в комнате или оставленный без источника, мог висеть вечно. Здесь каждая
     * ячейка распадается за всё прошедшее время; если источника давно нет и все шесть
     * соседей перекрыты блоками, распад ускоряется — «замурованный» газ уходит заметно
     * быстрее.
     */
    private static void cleanupStaleGas(ServerLevel level, LevelGas gas) {
        long now = level.getGameTime();
        float multiplier = CbcGcConfig.gasDecayMultiplier();
        long graceTicks = Math.max(SEALED_GRACE_TICKS,
                CbcGcConfig.gasUpdateIntervalTicks() * 2L);
        LongArrayList keys = new LongArrayList(gas.cells.keySet());
        BlockPos.MutableBlockPos face = new BlockPos.MutableBlockPos();

        for (long key : keys) {
            Cell cell = gas.cells.get(key);
            if (cell == null) {
                continue;
            }
            long elapsed = now - cell.lastDecayTick;
            if (elapsed <= 0L) {
                cell.lastDecayTick = now;
                continue;
            }
            int ticks = (int) Math.min(elapsed, MAX_CLEANUP_ELAPSED_TICKS);
            boolean sealed = now - cell.lastSourceTick > graceTicks
                    && !hasPassableNeighbour(level, key, gas.cellSize, face);
            if (sealed) {
                // В замурованной ячейке без источника газу неоткуда взяться: убираем его
                // сразу после льготного времени, иначе он висел бы вечно.
                removeCell(gas, key);
                continue;
            }
            cell.decay(ticks, multiplier);
            cell.lastDecayTick = now;
            if (cell.isEmpty()) {
                removeCell(gas, key);
            }
        }
    }

    private static boolean hasPassableNeighbour(ServerLevel level, long cellKey, int size,
                                                BlockPos.MutableBlockPos cursor) {
        int cellX = BlockPos.getX(cellKey);
        int cellY = BlockPos.getY(cellKey);
        int cellZ = BlockPos.getZ(cellKey);
        for (Direction direction : Direction.values()) {
            if (canFlow(level, cellX, cellY, cellZ, direction, size, cursor)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Смена размера ячейки на лету — редкость, но если админ поменял конфиг, старые ключи
     * станут бессмысленными. Проще один раз стереть газ, чем оставить мусор.
     */
    private static void syncCellSize(LevelGas gas) {
        int size = CbcGcConfig.gasCellSize();
        if (gas.cellSize == size) {
            return;
        }
        gas.cells.clear();
        gas.cellsByChunk.clear();
        gas.cellSize = size;
    }

    /** Множество чанков вокруг игроков. */
    private static LongOpenHashSet activeChunks(List<ServerPlayer> players, int radiusChunks) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        for (ServerPlayer player : players) {
            Vec3 physical=CbcGcBioSpace.world(player.level(),player.position());
            int centerX = sectionCoord(Mth.floor(physical.x));
            int centerZ = sectionCoord(Mth.floor(physical.z));
            for (int cx = centerX - radiusChunks; cx <= centerX + radiusChunks; cx++) {
                for (int cz = centerZ - radiusChunks; cz <= centerZ + radiusChunks; cz++) {
                    chunks.add(ChunkPos.asLong(cx, cz));
                }
            }
        }
        if(!players.isEmpty())for(long key:CbcGcFluidSpace.plotChunks(players.getFirst().serverLevel(),players,radiusChunks))chunks.add(key);
        return chunks;
    }

    /**
     * Ближние чанки первыми: при исчерпании бюджета дальний газ замирает, но тот, в котором
     * стоит игрок, обновляется всегда.
     */
    private static List<Long> sortedByDistance(LongOpenHashSet chunks, List<ServerPlayer> players) {
        List<Long> list = new ArrayList<>(chunks.size());
        for (long key : chunks) {
            list.add(key);
        }
        list.sort(Comparator.comparingDouble(key -> distanceSqToNearestPlayer(key, players)));
        return list;
    }

    private static double distanceSqToNearestPlayer(long chunkKey, List<ServerPlayer> players) {
        double x = (ChunkPos.getX(chunkKey) << 4) + 8.0D;
        double z = (ChunkPos.getZ(chunkKey) << 4) + 8.0D;
        double best = Double.MAX_VALUE;
        for (ServerPlayer player : players) {
            Vec3 physical=CbcGcBioSpace.world(player.level(),player.position());
            double dx = physical.x - x;
            double dz = physical.z - z;
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best;
    }

    // ---------------------------------------------------------------------------------
    // Sources
    // ---------------------------------------------------------------------------------

    /**
     * Регистрация источника-жидкости. Вызывается блоком при установке и на случайном тике,
     * чтобы источник, пришедший из старого мира или команды, тоже попал в реестр.
     */
    public static void registerSource(ServerLevel level, BlockPos pos) {
        if (!CbcGcConfig.gasFieldEnabled()) {
            return;
        }
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            // Игроков рядом ещё нет; чанк зарегистрируется при первом обходе.
            return;
        }
        if (agentAt(level.getBlockState(pos)) == null) {
            return;
        }
        long chunkKey = ChunkPos.asLong(pos);
        gas.sourcesByChunk.computeIfAbsent(chunkKey, key -> new LongOpenHashSet())
                .add(pos.asLong());
    }

    public static void unregisterSource(ServerLevel level, BlockPos pos) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return;
        }
        long chunkKey = ChunkPos.asLong(pos);
        LongOpenHashSet sources = gas.sourcesByChunk.get(chunkKey);
        if (sources == null) {
            return;
        }
        sources.remove(pos.asLong());
        if (sources.isEmpty()) {
            gas.sourcesByChunk.remove(chunkKey);
        }
    }

    /**
     * Один раз на чанк за сессию: находит жидкости, которые уже были в мире до появления
     * игрока (или пришли из сохранения), и регистрирует их. Секции без подходящей палитры
     * пропускаются целиком.
     */
    private static void discoverChunk(ServerLevel level, LevelGas gas, long chunkKey) {
        if (!gas.discoveredChunks.add(chunkKey)) {
            return;
        }
        int chunkX = ChunkPos.getX(chunkKey);
        int chunkZ = ChunkPos.getZ(chunkKey);
        LevelChunk chunk = CbcGcFluidSpace.loadedChunk(level,chunkX,chunkZ);
        if (chunk == null) {
            gas.discoveredChunks.remove(chunkKey);
            return;
        }

        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int index = 0; index < sections.length; index++) {
            if (!sections[index].maybeHas(CbcGcGasField::mayHoldAgent)) {
                continue;
            }
            int baseY = level.getSectionYFromSectionIndex(index) << 4;
            for (int y = baseY; y < baseY + 16; y++) {
                for (int z = minZ; z < minZ + 16; z++) {
                    for (int x = minX; x < minX + 16; x++) {
                        cursor.set(x, y, z);
                        if (agentAt(chunk.getBlockState(cursor)) == null) {
                            continue;
                        }
                        long sourceChunk = ChunkPos.asLong(x >> 4, z >> 4);
                        gas.sourcesByChunk.computeIfAbsent(sourceChunk,
                                key -> new LongOpenHashSet()).add(cursor.asLong());
                    }
                }
            }
        }
    }

    /** Может ли состояние в палитре давать пар: наша жидкость с непустым VaporShape. */
    private static boolean mayHoldAgent(BlockState state) {
        return agentAt(state) != null;
    }

    private static Agent agentAt(BlockState state) {
        Agent agent = CbcGcCwaFluids.agent(CbcGcCwaFluids.agentKeyOf(state.getFluidState()));
        return agent != null && agent.vapor() != null ? agent : null;
    }

    private static Agent agentAt(ServerLevel level, BlockPos pos) {
        return agentAt(level.getBlockState(pos));
    }

    // ---------------------------------------------------------------------------------
    // Emission, diffusion, decay
    // ---------------------------------------------------------------------------------

    private static void emit(ServerLevel level, LevelGas gas, List<Long> activeChunks) {
        float seconds = CbcGcConfig.gasUpdateIntervalTicks() / 20.0F;
        float puddleAmount = CbcGcConfig.gasEmissionPerSourcePerSecond() * seconds;
        float machineAmount = CbcGcConfig.gasEmissionPerMachinePerSecond() * seconds;
        int maxAgents = CbcGcConfig.gasMaxAgentsPerCell();
        var activeSet=new HashSet<Long>(activeChunks);

        for (long chunkKey : activeChunks) {
            LongOpenHashSet sources = gas.sourcesByChunk.get(chunkKey);
            if (sources != null) {
                LongIterator iterator = sources.iterator();
                while (iterator.hasNext()) {
                    BlockPos pos = BlockPos.of(iterator.nextLong());
                    if (!level.isLoaded(pos)) {
                        iterator.remove();
                        continue;
                    }
                    Agent agent = agentAt(level, pos);
                    if (agent == null) {
                        iterator.remove();
                        continue;
                    }
                    if(!activeSet.contains(ChunkPos.asLong(BlockPos.containing(CbcGcBioSpace.world(level,pos.getCenter())))))continue;
                    add(level, gas, pos, agent, puddleAmount * vaporFactor(agent), maxAgents);
                }
                if (sources.isEmpty()) {
                    gas.sourcesByChunk.remove(chunkKey);
                }
            }

            // Миксер — открытая машина: его содержимое варится в чаше под ним и дымит.
            LevelChunk chunk = CbcGcFluidSpace.loadedChunk(level,ChunkPos.getX(chunkKey),
                    ChunkPos.getZ(chunkKey));
            if (chunk == null) {
                continue;
            }
            for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                if (!(blockEntity instanceof AluminumMixerBlockEntity mixer)) {
                    continue;
                }
                Agent agent = mixer.vaporAgent();
                if (agent == null || agent.vapor() == null) {
                    continue;
                }
                if(!activeSet.contains(ChunkPos.asLong(BlockPos.containing(CbcGcBioSpace.world(level,blockEntity.getBlockPos().getCenter())))))continue;
                add(level, gas, blockEntity.getBlockPos(), agent,
                        machineAmount * vaporFactor(agent), maxAgents);
            }
        }
    }

    private static float vaporFactor(Agent agent) {
        if (agent.vapor() == null) {
            return 0.0F;
        }
        return Math.max(0.25F, agent.vapor().particles() / 3.0F);
    }

    private static void add(ServerLevel level, LevelGas gas, BlockPos pos, Agent agent,
                            float amount, int maxAgents) {
        if (amount <= 0.0F) {
            return;
        }
        BlockPos physical=BlockPos.containing(CbcGcBioSpace.world(level,pos.getCenter()));
        long cellKey = cellKey(physical.getX(), physical.getY(), physical.getZ(), gas.cellSize);
        Cell cell = getOrCreateCell(level, gas, cellKey);
        cell.add(agent.agentKey(), amount, maxAgents);
        cell.markSource(level.getGameTime());
    }

    private static void diffuse(ServerLevel level, LevelGas gas, List<Long> active,
                                LongOpenHashSet activeSet) {
        float diffusion = CbcGcConfig.gasDiffusion();
        float buoyancy = CbcGcConfig.gasBuoyancy();
        float decayMultiplier = CbcGcConfig.gasDecayMultiplier();
        int budget = CbcGcConfig.gasMaxActiveCellsPerLevel();
        CbcGcWind.Wind wind = CbcGcWind.get(level);
        int processed = 0;

        for (long chunkKey : active) {
            LongOpenHashSet cellKeys = gas.cellsByChunk.get(chunkKey);
            if (cellKeys == null || cellKeys.isEmpty()) {
                continue;
            }

            LongArrayList snapshot = new LongArrayList(cellKeys.size());
            for (long key : cellKeys) {
                snapshot.add(key);
            }

            for (long cellKey : snapshot) {
                if (processed >= budget) {
                    return;
                }
                Cell cell = gas.cells.get(cellKey);
                if (cell == null) {
                    continue;
                }
                processed++;
                diffuseCell(level, gas, activeSet, cellKey, cell, diffusion, buoyancy, wind);
                long now = level.getGameTime();
                int elapsed = (int) Math.max(0L, Math.min(now - cell.lastDecayTick,
                        MAX_CLEANUP_ELAPSED_TICKS));
                if (elapsed > 0) {
                    cell.decay(elapsed, decayMultiplier);
                }
                cell.lastDecayTick = now;
                if (cell.isEmpty()) {
                    removeCell(gas, cellKey);
                }
            }
        }
    }

    private static void diffuseCell(ServerLevel level, LevelGas gas, LongOpenHashSet activeSet,
                                    long cellKey, Cell cell, float diffusion, float buoyancy,
                                    CbcGcWind.Wind wind) {
        int cellX = BlockPos.getX(cellKey);
        int cellY = BlockPos.getY(cellKey);
        int cellZ = BlockPos.getZ(cellKey);
        int size = gas.cellSize;
        float spreadMultiplier = CbcGcConfig.gasSpreadMultiplier();
        Vec3 windDirection = wind.direction();
        // Под землёй ветра нет: ниже WIND_MIN_HEIGHT газ движется только диффузией
        // и плавучестью, иначе выстрел в туннель сдувало бы вдоль штрека.
        double windStrength = CbcGcGasMath.windStrengthAt(cellY * size, wind.strength());
        BlockPos.MutableBlockPos faceCursor = new BlockPos.MutableBlockPos();

        for (Direction direction : Direction.values()) {
            if (!canFlow(level, cellX, cellY, cellZ, direction, size, faceCursor)) {
                continue;
            }
            long neighborKey = BlockPos.asLong(cellX + direction.getStepX(),
                    cellY + direction.getStepY(), cellZ + direction.getStepZ());
            long neighborChunk = chunkKeyOfCell(neighborKey, size);
            if (!activeSet.contains(neighborChunk)) {
                // За пределы активной зоны газ не уходит: иначе он копился бы в чанках,
                // где никто не бывает, и всплывал бы при возвращении игрока.
                continue;
            }
            Cell neighbor = getOrCreateCell(level, gas, neighborKey);
            int maxAgents = CbcGcConfig.gasMaxAgentsPerCell();
            double windDot = direction.getStepX() * windDirection.x
                    + direction.getStepY() * windDirection.y
                    + direction.getStepZ() * windDirection.z;

            for (Map.Entry<String, Float> entry : cell.agents().entrySet()) {
                String key = entry.getKey();
                float concentration = entry.getValue();
                float agentDiffusion = Math.min(0.55F,
                        diffusion * CbcGcGasMath.spreadMultiplier(key) * spreadMultiplier);
                float base = concentration * agentDiffusion / 6.0F;
                float bias = CbcGcGasMath.buoyancyOf(key) * buoyancy;
                float extra = 0.0F;
                if (direction == Direction.DOWN && bias > 0.0F) {
                    extra = concentration * bias / 6.0F;
                } else if (direction == Direction.UP && bias < 0.0F) {
                    extra = concentration * -bias / 6.0F;
                }
                float windExtra = 0.0F;
                if (windDot > 0.0D) {
                    windExtra = (float) (concentration * windStrength * 0.025D * windDot);
                }
                float flux = Math.min(base + extra + windExtra, concentration * 0.5F);
                if (flux <= 0.0F) {
                    continue;
                }
                cell.add(key, -flux, maxAgents);
                neighbor.add(key, flux, maxAgents);
            }
        }
    }

    private static boolean canFlow(ServerLevel level, int cellX, int cellY, int cellZ,
                                   Direction direction, int size, BlockPos.MutableBlockPos face) {
        int originX = cellX * size;
        int originY = cellY * size;
        int originZ = cellZ * size;
        int half = size / 2;
        int x = originX + half;
        int y = originY + half;
        int z = originZ + half;
        switch (direction) {
            case UP -> y = originY + size;
            case DOWN -> y = originY - 1;
            case NORTH -> z = originZ - 1;
            case SOUTH -> z = originZ + size;
            case WEST -> x = originX - 1;
            case EAST -> x = originX + size;
        }
        face.set(x, y, z);
        if (!level.isLoaded(face)) {
            return false;
        }
        BlockState state = level.getBlockState(face);
        if(!state.isAir() && !state.canBeReplaced())return false;
        if(CbcGcBioSpace.physics()) {
            Vec3 from=new Vec3(originX+size/2.0,originY+size/2.0,originZ+size/2.0);
            Vec3 to=from.add(direction.getStepX()*size,direction.getStepY()*size,direction.getStepZ()*size);
            return level.clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,(net.minecraft.world.entity.Entity)null)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
        }
        return true;
    }

    private static Cell getOrCreateCell(ServerLevel level, LevelGas gas, long cellKey) {
        Cell cell = gas.cells.get(cellKey);
        if (cell == null) {
            cell = new Cell();
            cell.lastDecayTick = level.getGameTime();
            gas.cells.put(cellKey, cell);
            long chunkKey = chunkKeyOfCell(cellKey, gas.cellSize);
            gas.cellsByChunk.computeIfAbsent(chunkKey, key -> new LongOpenHashSet()).add(cellKey);
        }
        return cell;
    }

    private static void removeCell(LevelGas gas, long cellKey) {
        gas.cells.remove(cellKey);
        long chunkKey = chunkKeyOfCell(cellKey, gas.cellSize);
        LongOpenHashSet cells = gas.cellsByChunk.get(chunkKey);
        if (cells != null) {
            cells.remove(cellKey);
            if (cells.isEmpty()) {
                gas.cellsByChunk.remove(chunkKey);
            }
        }
    }

    // ---------------------------------------------------------------------------------
    // Exposure
    // ---------------------------------------------------------------------------------

    private static void expose(ServerLevel level, LevelGas gas, List<ServerPlayer> players,
                               int exposureInterval) {
        Set<UUID> seen = new HashSet<>();
        double radius = Math.min(32.0D, CbcGcConfig.gasActiveRadiusChunks() * 16.0D);
        for (ServerPlayer player : players) {
            AABB box = CbcGcBioSpace.bounds(player).inflate(radius);
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!seen.add(entity.getUUID())) {
                    continue;
                }
                exposeEntity(gas, entity, exposureInterval);
            }
        }
    }

    /**
     * Доза по концентрации в ячейке торса. Каждое вещество проверяется отдельно: в одной
     * ячейке может быть и хлор, и фосген, и маска защищает от них по-разному.
     */
    private static void exposeEntity(LevelGas gas, LivingEntity entity, int exposureInterval) {
        if (!entity.isAlive() || entity.isSpectator()) {
            return;
        }
        Vec3 physical=CbcGcBioSpace.world(entity.level(),entity.position().add(0,entity.getBbHeight()*.5,0));
        long cellKey = cellKey(Mth.floor(physical.x), Mth.floor(physical.y), Mth.floor(physical.z),
                gas.cellSize);
        Cell cell = gas.cells.get(cellKey);
        if (cell == null) {
            return;
        }

        List<Map.Entry<String, Float>> agents = new ArrayList<>(cell.agents().entrySet());
        agents.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));

        float threshold = CbcGcConfig.gasExposureThreshold();
        int maxAgents = CbcGcConfig.gasMaxAgentsPerCell();
        int applied = 0;
        for (Map.Entry<String, Float> entry : agents) {
            if (applied >= maxAgents || entry.getValue() < threshold) {
                break;
            }
            Agent agent = CbcGcCwaFluids.agent(entry.getKey());
            if (agent == null) {
                continue;
            }
            applied++;
            int ticks = Math.max(1, Math.round(exposureInterval
                    * Math.min(1.0F, entry.getValue())));
            CbcGcCwaFluids.apply(entity, agent, false, CbcGcCwaFluids.Exposure.VAPOR, ticks);
        }
    }

    // ---------------------------------------------------------------------------------
    // Particles
    // ---------------------------------------------------------------------------------

    private static void particles(ServerLevel level, LevelGas gas, List<ServerPlayer> players) {
        float density = CbcGcConfig.gasParticleDensity();
        if (density <= 0.0F) {
            return;
        }
        float threshold = CbcGcConfig.gasParticleThreshold();
        double reach = CbcGcConfig.gasParticleReachBlocks();
        double reachSq = reach * reach;
        // Плотность частиц на объём, а не на ячейку: иначе cellSize=1 давал бы в 64 раза
        // больше дыма, чем cellSize=4, при том же реальном объёме газа.
        float volumeFactor = gas.cellSize * gas.cellSize * gas.cellSize / 64.0F;
        var sample=gas.visualCells;
        sample.reset(level.getGameTime());
        // View existing cells farther away without discovering chunks, advancing
        // diffusion or expanding the gameplay-active radius.
        var visualChunks=activeChunks(players,(int)Math.ceil(reach/16.0)+1);

        for (long chunkKey : visualChunks) {
            LongOpenHashSet cellKeys = gas.cellsByChunk.get(chunkKey);
            if (cellKeys == null) {
                continue;
            }
            for (long cellKey : cellKeys) {
                Cell cell = gas.cells.get(cellKey);
                if (cell == null) {
                    continue;
                }
                String key = cell.dominant();
                if (key == null || cell.get(key) < threshold) {
                    continue;
                }
                Agent agent = CbcGcCwaFluids.agent(key);
                if (agent == null || agent.vapor() == null) {
                    continue;
                }

                Vec3 center = cellCenter(cellKey, gas.cellSize);
                boolean visible = false;
                for (ServerPlayer player : players) {
                    if (CbcGcBioSpace.world(level,player.position()).distanceToSqr(center) <= reachSq) {
                        visible = true;
                        break;
                    }
                }
                if (!visible) {
                    continue;
                }
                sample.offer(cellKey);
            }
        }
        sample.shuffle();
        for(int i=0;i<sample.size();i++) {
                long cellKey=sample.key(i);
                Cell cell=gas.cells.get(cellKey);
                String key=cell.dominant();
                Agent agent=CbcGcCwaFluids.agent(key);
                Vec3 center=cellCenter(cellKey,gas.cellSize);

                CbcGcCwaFluids.VaporShape vapor = agent.vapor();
                int count = Mth.clamp(Math.round(vapor.particles() * density
                                * Math.min(1.0F, cell.get(key)) * volumeFactor),
                        1, MAX_PARTICLES_PER_CELL);
                int color = CbcGcGasMath.vaporColor(agent.effect().value().getColor(),
                        COLOR_WHITENING);
                CbcGcVaporParticleOptions options =
                        new CbcGcVaporParticleOptions(color, vapor.scale());

                double x = center.x + (level.getRandom().nextDouble() - 0.5D) * gas.cellSize;
                double y = center.y + (level.getRandom().nextDouble() - 0.5D) * gas.cellSize;
                double z = center.z + (level.getRandom().nextDouble() - 0.5D) * gas.cellSize;
                for(ServerPlayer player:players) {
                    if(CbcGcBioSpace.world(level,player.position()).distanceToSqr(center)>reachSq)continue;
                    // Long-distance flag bypasses vanilla's 32-block cutoff;
                    // our per-player reach and client fog budget remain enforced.
                    level.sendParticles(player, options, true, x, y, z, count,
                        vapor.spread() * 0.5D, vapor.verticalSpread() * 0.5D,
                        vapor.spread() * 0.5D, 0.0D);
                }
        }
    }

    private static Vec3 cellCenter(long cellKey, int size) {
        return new Vec3(BlockPos.getX(cellKey) * (double) size + size / 2.0D,
                BlockPos.getY(cellKey) * (double) size + size / 2.0D,
                BlockPos.getZ(cellKey) * (double) size + size / 2.0D);
    }

    // ---------------------------------------------------------------------------------
    // Keys, cleanup, test hooks
    // ---------------------------------------------------------------------------------

    private static long cellKey(int x, int y, int z, int size) {
        return BlockPos.asLong(Math.floorDiv(x, size), Math.floorDiv(y, size),
                Math.floorDiv(z, size));
    }

    private static long chunkKeyOfCell(long cellKey, int size) {
        int blockX = BlockPos.getX(cellKey) * size;
        int blockZ = BlockPos.getZ(cellKey) * size;
        return ChunkPos.asLong(sectionCoord(blockX), sectionCoord(blockZ));
    }

    private static int sectionCoord(int blockCoord) {
        return blockCoord >> 4;
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return;
        }
        long chunkKey = event.getChunk().getPos().toLong();
        gas.discoveredChunks.remove(chunkKey);
        gas.sourcesByChunk.remove(chunkKey);
        LongOpenHashSet cells = gas.cellsByChunk.remove(chunkKey);
        if (cells != null) {
            for (long cellKey : cells) {
                gas.cells.remove(cellKey);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LEVELS.clear();
        CbcGcWind.clearAll();
    }

    /** Тестовый вход: положить газ в ячейку блок-позиции. */
    public static void emitForTest(ServerLevel level, BlockPos pos, String agentKey, float amount) {
        Agent agent = CbcGcCwaFluids.agent(agentKey);
        if (agent == null) {
            return;
        }
        LevelGas gas = LEVELS.computeIfAbsent(level, key -> new LevelGas());
        if (gas.cellSize <= 0) {
            gas.cellSize = CbcGcConfig.gasCellSize();
        }
        add(level, gas, pos, agent, amount, CbcGcConfig.gasMaxAgentsPerCell());
    }

    /** Test hook for the real visual selection and packet delivery, without simulation. */
    public static void particlesForTest(ServerLevel level, ServerPlayer observer) {
        LevelGas gas=LEVELS.get(level);
        if(gas!=null)particles(level,gas,List.of(observer));
    }

    /** Тестовый вход: применить дозу к сущности по текущей ячейке. */
    public static void exposeForTest(ServerLevel level, LivingEntity entity, int exposureTicks) {
        LevelGas gas = LEVELS.get(level);
        if (gas != null) {
            exposeEntity(gas, entity, exposureTicks);
        }
    }

    public static float concentrationForTest(ServerLevel level, BlockPos pos, String agentKey) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return 0.0F;
        }
        Cell cell = gas.cells.get(cellKey(pos.getX(), pos.getY(), pos.getZ(), gas.cellSize));
        return cell == null ? 0.0F : cell.get(agentKey);
    }

    /** Тестовый вход: полностью очистить поле и ветер измерения. */
    public static void clearForTest(ServerLevel level) {
        LEVELS.remove(level);
        CbcGcWind.clear(level);
    }

    /** Тестовый вход: один проход диффузии/распада вокруг позиции, без игроков. */
    public static void diffuseForTest(ServerLevel level, BlockPos pos) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return;
        }
        int centerX = sectionCoord(pos.getX());
        int centerZ = sectionCoord(pos.getZ());
        LongOpenHashSet activeSet = new LongOpenHashSet();
        for (int cx = centerX - 2; cx <= centerX + 2; cx++) {
            for (int cz = centerZ - 2; cz <= centerZ + 2; cz++) {
                activeSet.add(ChunkPos.asLong(cx, cz));
            }
        }
        List<Long> active = new ArrayList<>(activeSet.size());
        for (long key : activeSet) {
            active.add(key);
        }
        diffuse(level, gas, active, activeSet);
    }

    /** Тестовый вход: найти источники вокруг позиции и выдать газ без игроков. */
    public static void discoverAndEmitForTest(ServerLevel level, BlockPos pos) {
        LevelGas gas = LEVELS.computeIfAbsent(level, key -> new LevelGas());
        syncCellSize(gas);
        LongOpenHashSet activeSet = new LongOpenHashSet();
        for(var center:List.of(pos,BlockPos.containing(CbcGcBioSpace.world(level,pos.getCenter())))) {
        int centerX = sectionCoord(center.getX());
        int centerZ = sectionCoord(center.getZ());
        for (int cx = centerX - 1; cx <= centerX + 1; cx++) {
            for (int cz = centerZ - 1; cz <= centerZ + 1; cz++) {
                activeSet.add(ChunkPos.asLong(cx, cz));
            }
        }
        }
        List<Long> active = new ArrayList<>(activeSet.size());
        for (long key : activeSet) {
            active.add(key);
        }
        for (long key : active) {
            discoverChunk(level, gas, key);
        }
        emit(level, gas, active);
    }

    /**
     * Ячейки газа для отладочной отрисовки.
     *
     * <p>Возвращает только непустые ячейки в радиусе и не больше {@code max} штук. Это
     * серверный метод: клиент получает готовые рамки пакетом.
     */
    public static List<CbcGcGasDebugPayload.Cell> debugCells(ServerLevel level, Vec3 center,
                                                             double radius, int max) {
        if (!CbcGcConfig.gasFieldEnabled()) {
            return List.of();
        }
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return List.of();
        }

        List<DebugCell> found = new ArrayList<>();
        double radiusSq = radius * radius;
        // Отладка показывает то же, что видно как дым: пустые и почти нулевые ячейки
        // (остатки после диффузии) не должны превращаться в облако рамок.
        float minConcentration = CbcGcConfig.gasDebugThreshold();
        for (var entry : gas.cells.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            Cell cell = entry.getValue();
            Vec3 cellCenter = cellCenter(key, gas.cellSize);
            double distanceSq = cellCenter.distanceToSqr(center);
            if (distanceSq > radiusSq) {
                continue;
            }
            for (Map.Entry<String, Float> agentEntry : cell.agents().entrySet()) {
                if (agentEntry.getValue() < minConcentration) {
                    continue;
                }
                Agent agent = CbcGcCwaFluids.agent(agentEntry.getKey());
                if (agent == null) {
                    continue;
                }
                int color = CbcGcGasMath.vaporColor(agent.effect().value().getColor(), 35);
                found.add(new DebugCell(distanceSq, new CbcGcGasDebugPayload.Cell(
                        BlockPos.getX(key) * gas.cellSize,
                        BlockPos.getY(key) * gas.cellSize,
                        BlockPos.getZ(key) * gas.cellSize,
                        gas.cellSize,
                        agentEntry.getKey(),
                        agentEntry.getValue(),
                        color)));
            }
        }
        // Ближние ячейки важнее дальних: при упоре в потолок пакета пропадать должно
        // дальнее облако, а не то, в котором игрок стоит.
        found.sort(Comparator.comparingDouble(DebugCell::distanceSq));
        int limit = Math.min(max, found.size());
        List<CbcGcGasDebugPayload.Cell> cells = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            cells.add(found.get(i).cell());
        }
        return cells;
    }

    /** Пара «расстояние до игрока — готовая ячейка» для отсечения дальних при лимите. */
    private record DebugCell(double distanceSq, CbcGcGasDebugPayload.Cell cell) {
    }

    /**
     * Сводка по газам вокруг точки для газоанализатора.
     *
     * @param agentKey        вещество
     * @param cells           число газовых ячеек с этим веществом
     * @param blocks          объём в блоках (ячейки × cellSize³)
     * @param maxConcentration максимальная концентрация среди этих ячеек
     */
    public record GasSummary(String agentKey, int cells, int blocks,
                             float maxConcentration) {
    }

    /**
     * Какие вещества и в каком количестве есть в радиусе.
     *
     * <p>Считаются уникальные пространственные ячейки: если в одной ячейке два вещества,
     * каждое получит +1, но «блоков газа» не удвоится. Слабые остатки ниже порога не
     * попадают в сводку.
     */
    public static List<GasSummary> summarize(ServerLevel level, Vec3 center, double radius,
                                             float threshold, int maxAgents) {
        if (!CbcGcConfig.gasFieldEnabled()) {
            return List.of();
        }
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return List.of();
        }

        float minConcentration = Math.max(CbcGcGasMath.MIN_CONCENTRATION, threshold);
        double radiusSq = radius * radius;
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Float> maxima = new HashMap<>();

        for (var entry : gas.cells.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            Cell cell = entry.getValue();
            Vec3 cellCenter = cellCenter(key, gas.cellSize);
            if (cellCenter.distanceToSqr(center) > radiusSq) {
                continue;
            }
            for (Map.Entry<String, Float> agentEntry : cell.agents().entrySet()) {
                String agentKey = agentEntry.getKey();
                float concentration = agentEntry.getValue();
                if (concentration < minConcentration || CbcGcCwaFluids.agent(agentKey) == null) {
                    continue;
                }
                counts.merge(agentKey, 1, Integer::sum);
                maxima.merge(agentKey, concentration, Math::max);
            }
        }

        int volume = gas.cellSize * gas.cellSize * gas.cellSize;
        List<GasSummary> summaries = new ArrayList<>(counts.size());
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            summaries.add(new GasSummary(entry.getKey(), entry.getValue(),
                    entry.getValue() * volume,
                    maxima.getOrDefault(entry.getKey(), 0.0F)));
        }
        summaries.sort(Comparator.comparingInt(GasSummary::cells).reversed()
                .thenComparing(GasSummary::agentKey));
        if (maxAgents > 0 && summaries.size() > maxAgents) {
            return new ArrayList<>(summaries.subList(0, maxAgents));
        }
        return summaries;
    }

    /** Только наличие веществ в радиусе, без количеств — для пассивного газоанализатора. */
    public static List<String> detectAgents(ServerLevel level, Vec3 center, double radius,
                                            float threshold, int maxAgents) {
        return summarize(level, center, radius, threshold, maxAgents).stream()
                .map(GasSummary::agentKey)
                .distinct()
                .toList();
    }

    /**
     * Облако газа от жидкостного снаряда или реакции: заполняет ячейки вокруг точки удара.
     *
     * <p>Это не замена облаку CBC, а дополнение к нему. Сущность {@code GasCloudEntity}
     * рисует дым и накладывает эффекты, но живёт отдельно от газового поля: газоанализатор,
     * отладочные команды и диффузия её не видят. Поэтому снаряд наполняет и поле — тогда
     * вещество расходится по комнате, копится в низинах и работает по тем же правилам, что
     * лужа из ведра.
     *
     * <p>Газ ставится только в воздух и заменяемые блоки: иначе облако оказалось бы внутри
     * стены. Концентрация падает от центра к краю сферы, но не ниже 20% от заданной —
     * иначе на границе получились бы ячейки, которые не действуют ни на кого.
     *
     * @param level    серверный мир
     * @param center   точка удара
     * @param agentKey ключ вещества
     * @param amount   концентрация в центре (0..1)
     * @param radius   радиус сферы в блоках
     * @return сколько ячеек получило газ
     */
    public static int emitCloud(ServerLevel level, BlockPos center, String agentKey,
                                float amount, int radius) {
        if (!CbcGcConfig.gasFieldEnabled()) {
            return 0;
        }
        Agent agent = CbcGcCwaFluids.agent(agentKey);
        if (agent == null || amount <= 0.0F) {
            return 0;
        }

        LevelGas gas = LEVELS.computeIfAbsent(level, key -> new LevelGas());
        if (gas.cellSize <= 0) {
            gas.cellSize = CbcGcConfig.gasCellSize();
        } else {
            syncCellSize(gas);
        }

        int size = Math.max(1, radius);
        int maxAgents = CbcGcConfig.gasMaxAgentsPerCell();
        float peak = Math.min(amount, CbcGcGasMath.MAX_CONCENTRATION);
        int placed = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int dx = -size; dx <= size; dx++) {
            for (int dy = -size; dy <= size; dy++) {
                for (int dz = -size; dz <= size; dz++) {
                    int distanceSq = dx * dx + dy * dy + dz * dz;
                    if (distanceSq > size * size) {
                        continue;
                    }
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(cursor);
                    if (!state.isAir() && !state.canBeReplaced()) {
                        continue;
                    }
                    float falloff = 1.0F - (float) Math.sqrt(distanceSq) / (size + 1.0F);
                    float value = peak * Math.max(0.2F, falloff);
                    if (value < CbcGcGasMath.MIN_CONCENTRATION) {
                        continue;
                    }
                    add(level, gas, cursor, agent, value, maxAgents);
                    placed++;
                }
            }
        }
        return placed;
    }

    // ---------------------------------------------------------------------------------
    // Admin diagnostics
    // ---------------------------------------------------------------------------------

    /** Снимок одной ячейки для отладочных команд. */
    public record CellInfo(BlockPos origin, int size, Map<String, Float> agents, float total,
                           boolean sourceKnown, long sourceAgeTicks) {
        public BlockPos center() {
            return origin.offset(size / 2, size / 2, size / 2);
        }
    }

    /** Сводка по чанку: сколько ячеек, какое вещество преобладает и где самая плотная точка. */
    public record ChunkGasInfo(int chunkX, int chunkZ, int cells, int blocks, float total,
                               String dominant, BlockPos hottest) {
    }

    /** Общая сводка по газовому полю измерения. */
    public record FieldStats(int cellSize, int cells, int staleCells, int chunks,
                             int discoveredChunks, int sources, int blocks, float total,
                             float maxConcentration, Map<String, Float> perAgent,
                             long oldestSourceAgeTicks) {
    }

    /** Есть ли в измерении хоть одно газовое поле (даже пустое). */
    public static boolean hasField(ServerLevel level) {
        return LEVELS.containsKey(level);
    }

    /**
     * Топ ячеек по суммарной концентрации.
     *
     * <p>Команда ручная и редкая, поэтому копирование карт веществ допустимо: она
     * выполняется один раз по запросу админа, а не в тике.
     */
    public static List<CellInfo> topCells(ServerLevel level, int limit) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null || limit <= 0) {
            return List.of();
        }
        long now = level.getGameTime();
        List<CellInfo> all = new ArrayList<>(gas.cells.size());
        for (var entry : gas.cells.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            Cell cell = entry.getValue();
            float total = 0.0F;
            for (float value : cell.agents().values()) {
                total += value;
            }
            if (total < CbcGcGasMath.MIN_CONCENTRATION) {
                continue;
            }
            all.add(snapshot(key, gas.cellSize, cell, total, now));
        }
        all.sort(Comparator.comparingDouble(CellInfo::total).reversed()
                .thenComparing(info -> info.origin().getX()));
        return all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }

    /** Топ чанков по суммарной концентрации газа. */
    public static List<ChunkGasInfo> topChunks(ServerLevel level, int limit) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null || limit <= 0) {
            return List.of();
        }
        int volume = gas.cellSize * gas.cellSize * gas.cellSize;
        List<ChunkGasInfo> all = new ArrayList<>(gas.cellsByChunk.size());
        for (var entry : gas.cellsByChunk.long2ObjectEntrySet()) {
            long chunkKey = entry.getLongKey();
            int cells = 0;
            float total = 0.0F;
            Map<String, Float> sums = new HashMap<>();
            BlockPos hottest = null;
            float hottestTotal = -1.0F;
            for (long cellKey : entry.getValue()) {
                Cell cell = gas.cells.get(cellKey);
                if (cell == null) {
                    continue;
                }
                cells++;
                float cellTotal = 0.0F;
                for (var agentEntry : cell.agents().entrySet()) {
                    total += agentEntry.getValue();
                    cellTotal += agentEntry.getValue();
                    sums.merge(agentEntry.getKey(), agentEntry.getValue(), Float::sum);
                }
                if (cellTotal > hottestTotal) {
                    hottestTotal = cellTotal;
                    hottest = new BlockPos(BlockPos.getX(cellKey) * gas.cellSize,
                            BlockPos.getY(cellKey) * gas.cellSize,
                            BlockPos.getZ(cellKey) * gas.cellSize)
                            .offset(gas.cellSize / 2, gas.cellSize / 2, gas.cellSize / 2);
                }
            }
            if (cells == 0) {
                continue;
            }
            String dominant = null;
            float best = -1.0F;
            for (var agentEntry : sums.entrySet()) {
                if (agentEntry.getValue() > best) {
                    best = agentEntry.getValue();
                    dominant = agentEntry.getKey();
                }
            }
            all.add(new ChunkGasInfo(ChunkPos.getX(chunkKey), ChunkPos.getZ(chunkKey),
                    cells, cells * volume, total, dominant, hottest));
        }
        all.sort(Comparator.comparingDouble(ChunkGasInfo::total).reversed()
                .thenComparingInt(ChunkGasInfo::chunkX));
        return all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }

    /** Ячейка, накрывающая блок, либо {@code null}. */
    public static CellInfo cellAt(ServerLevel level, BlockPos pos) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null || gas.cellSize <= 0) {
            return null;
        }
        long key = cellKey(pos.getX(), pos.getY(), pos.getZ(), gas.cellSize);
        Cell cell = gas.cells.get(key);
        if (cell == null) {
            return null;
        }
        float total = 0.0F;
        for (float value : cell.agents().values()) {
            total += value;
        }
        return snapshot(key, gas.cellSize, cell, total, level.getGameTime());
    }

    /**
     * Сводка по полю измерения: ячейки, объём, вещества, возраст источника и
     * сколько ячеек осталось в уже выгруженных чанках (в норме — ноль).
     */
    public static FieldStats stats(ServerLevel level) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null || gas.cellSize <= 0) {
            return new FieldStats(-1, 0, 0, 0, 0, 0, 0, 0.0F, 0.0F, Map.of(), -1L);
        }
        long now = level.getGameTime();
        int volume = gas.cellSize * gas.cellSize * gas.cellSize;
        int stale = 0;
        float total = 0.0F;
        float max = 0.0F;
        long oldestSource = -1L;
        Map<String, Float> perAgent = new HashMap<>();
        for (var entry : gas.cells.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            Cell cell = entry.getValue();
            if (!isCellChunkLoaded(level, key, gas.cellSize)) {
                stale++;
            }
            for (var agentEntry : cell.agents().entrySet()) {
                float value = agentEntry.getValue();
                total += value;
                max = Math.max(max, value);
                perAgent.merge(agentEntry.getKey(), value, Float::sum);
            }
            if (cell.lastSourceTick > 0L) {
                long age = Math.max(0L, now - cell.lastSourceTick);
                oldestSource = Math.max(oldestSource, age);
            }
        }
        return new FieldStats(gas.cellSize, gas.cells.size(), stale, gas.cellsByChunk.size(),
                gas.discoveredChunks.size(), totalSources(gas), gas.cells.size() * volume,
                total, max, perAgent, oldestSource);
    }

    /**
     * Полная очистка газового поля измерения.
     *
     * <p>Вместе с ячейками забываются источники и отметки об обнаруженных чанках:
     * следующий проход заново найдёт лужи в загруженных чанках. Иначе после очистки
     * газ вернулся бы только из уже известных источников. Сами блоки жидкости не
     * трогаются — это имущество игрока.
     *
     * @return сколько ячеек удалено
     */
    public static int clearGas(ServerLevel level) {
        LevelGas gas = LEVELS.get(level);
        if (gas == null) {
            return 0;
        }
        int removed = gas.cells.size();
        gas.cells.clear();
        gas.cellsByChunk.clear();
        gas.sourcesByChunk.clear();
        gas.discoveredChunks.clear();
        return removed;
    }

    private static int totalSources(LevelGas gas) {
        int count = 0;
        for (var entry : gas.sourcesByChunk.long2ObjectEntrySet()) {
            count += entry.getValue().size();
        }
        return count;
    }

    private static boolean isCellChunkLoaded(ServerLevel level, long cellKey, int size) {
        int blockX = BlockPos.getX(cellKey) * size;
        int blockZ = BlockPos.getZ(cellKey) * size;
        return level.getChunkSource().getChunkNow(sectionCoord(blockX), sectionCoord(blockZ)) != null;
    }

    private static CellInfo snapshot(long key, int size, Cell cell, float total, long now) {
        BlockPos origin = new BlockPos(BlockPos.getX(key) * size, BlockPos.getY(key) * size,
                BlockPos.getZ(key) * size);
        boolean known = cell.lastSourceTick > 0L;
        return new CellInfo(origin, size, new HashMap<>(cell.agents()), total, known,
                known ? Math.max(0L, now - cell.lastSourceTick) : -1L);
    }

    // ---------------------------------------------------------------------------------
    // Data
    // ---------------------------------------------------------------------------------

    private static final class LevelGas {
        final CbcGcVisualCellSampler visualCells=new CbcGcVisualCellSampler(MAX_PARTICLE_CELLS);
        final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<LongOpenHashSet> cellsByChunk = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<LongOpenHashSet> sourcesByChunk = new Long2ObjectOpenHashMap<>();
        final LongOpenHashSet discoveredChunks = new LongOpenHashSet();
        int cellSize = -1;
    }

    /**
     * Одна ячейка. Веществ обычно одно-два, поэтому обычная маленькая HashMap уместнее
     * массива на все 18 агентов: пустые ячейки не должны платить за весь реестр.
     */
    private static final class Cell {
        private final Map<String, Float> agents = new HashMap<>(2);
        private long lastDecayTick;
        private long lastSourceTick;

        void markSource(long gameTime) {
            lastSourceTick = gameTime;
        }

        Map<String, Float> agents() {
            return agents;
        }

        float get(String key) {
            Float value = agents.get(key);
            return value == null ? 0.0F : value;
        }

        void add(String key, float amount, int maxAgents) {
            Float current = agents.get(key);
            if (current == null) {
                if (amount <= 0.0F || agents.size() >= maxAgents) {
                    return;
                }
                agents.put(key, Math.min(CbcGcGasMath.MAX_CONCENTRATION, amount));
                return;
            }
            float next = Math.max(0.0F, Math.min(CbcGcGasMath.MAX_CONCENTRATION,
                    current + amount));
            agents.put(key, next);
        }

        void decay(int intervalTicks, float multiplier) {
            Iterator<Map.Entry<String, Float>> iterator = agents.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, Float> entry = iterator.next();
                float factor = CbcGcGasMath.decayFactor(intervalTicks,
                        CbcGcGasMath.halfLifeSeconds(entry.getKey()), multiplier);
                float next = entry.getValue() * factor;
                if (next < CbcGcGasMath.MIN_CONCENTRATION) {
                    iterator.remove();
                } else {
                    entry.setValue(next);
                }
            }
        }

        boolean isEmpty() {
            return agents.isEmpty();
        }

        String dominant() {
            String best = null;
            float bestValue = -1.0F;
            for (Map.Entry<String, Float> entry : agents.entrySet()) {
                if (entry.getValue() > bestValue) {
                    bestValue = entry.getValue();
                    best = entry.getKey();
                }
            }
            return best;
        }
    }
}
