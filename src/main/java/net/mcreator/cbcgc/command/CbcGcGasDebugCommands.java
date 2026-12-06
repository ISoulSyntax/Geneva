package net.mcreator.cbcgc.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Админская отладка газового поля: {@code /cbc_gc gas ...}.
 *
 * <h2>Зачем</h2>
 * <p>Газ живёт только в памяти и только в загруженных чанках. Когда игрок жалуется,
 * что «травит в базе», а визуально ничего не видно, нужно ответить на три вопроса:
 * где именно газ, сколько его и откуда он берётся. Отладочный оверлей показывает
 * только ячейки в 32 блоках вокруг игрока, а команда — всё поле измерения.
 *
 * <h2>Что умеет</h2>
 * <ul>
 *   <li>{@code stats} — сводка: ячейки, объём, вещества, источники, конфиг;</li>
 *   <li>{@code top [n]} — топ ячеек; клик по строке телепортирует к ней;</li>
 *   <li>{@code chunks [n]} — топ чанков, если газ размазан по площади;</li>
 *   <li>{@code here} — ячейка под ногами игрока;</li>
 *   <li>{@code sources [radius]} — поиск блоков-источников (луж) в загруженных чанках;</li>
 *   <li>{@code tp [pos]} — телепорт к самой плотной ячейке или к заданной точке;</li>
 *   <li>{@code clear} — очистить поле измерения (блоки жидкости не трогаются);</li>
 *   <li>{@code watch on|off} — живая строка в actionbar с текущей сводкой.</li>
 * </ul>
 */
@EventBusSubscriber(modid = CbcGcMod.MODID)
public final class CbcGcGasDebugCommands {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;
    private static final int DEFAULT_SOURCE_RADIUS = 8;
    private static final int MAX_SOURCE_RADIUS = 32;
    private static final int MAX_SOURCE_LIST = 10;

    private static final int WATCH_INTERVAL_TICKS = 20;

    private static final Set<UUID> WATCHERS = new HashSet<>();
    private static int watchTick;

    private CbcGcGasDebugCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("gas")
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("stats")
                        .requires(admin())
                        .executes(context -> stats(context.getSource())))
                .then(Commands.literal("top")
                        .requires(admin())
                        .executes(context -> top(context.getSource(), DEFAULT_LIMIT))
                        .then(Commands.argument("limit", IntegerArgumentType.integer(1, MAX_LIMIT))
                                .executes(context -> top(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "limit")))))
                .then(Commands.literal("chunks")
                        .requires(admin())
                        .executes(context -> chunks(context.getSource(), DEFAULT_LIMIT))
                        .then(Commands.argument("limit", IntegerArgumentType.integer(1, MAX_LIMIT))
                                .executes(context -> chunks(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "limit")))))
                .then(Commands.literal("here")
                        .requires(admin())
                        .executes(context -> here(context.getSource())))
                .then(Commands.literal("sources")
                        .requires(admin())
                        .executes(context -> sources(context.getSource(), DEFAULT_SOURCE_RADIUS))
                        .then(Commands.argument("radius",
                                        IntegerArgumentType.integer(1, MAX_SOURCE_RADIUS))
                                .executes(context -> sources(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "radius")))))
                .then(Commands.literal("tp")
                        .requires(admin())
                        .executes(context -> teleport(context.getSource(), null))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> teleport(context.getSource(),
                                        BlockPosArgument.getBlockPos(context, "pos")))))
                .then(Commands.literal("clear")
                        .requires(admin())
                        .executes(context -> clear(context.getSource())))
                .then(Commands.literal("config")
                        .requires(admin())
                        .executes(context -> configList(context.getSource()))
                        .then(Commands.literal("help")
                                .executes(context -> configHelp(context.getSource())))
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        CbcGcConfig.gasEntries().stream()
                                                .map(CbcGcConfig.GasEntry::key)
                                                .toList(), builder))
                                .then(Commands.argument("value", StringArgumentType.word())
                                        .executes(context -> configSet(context.getSource(),
                                                StringArgumentType.getString(context, "key"),
                                                StringArgumentType.getString(context, "value"))))))
                .then(Commands.literal("watch")
                        .requires(admin())
                        .then(Commands.literal("on")
                                .executes(context -> watch(context.getSource(), true)))
                        .then(Commands.literal("off")
                                .executes(context -> watch(context.getSource(), false)))
                        .then(Commands.literal("status")
                                .executes(context -> watchStatus(context.getSource()))));
    }

    private static java.util.function.Predicate<CommandSourceStack> admin() {
        return source -> source.hasPermission(2);
    }

    // ---------------------------------------------------------------------------------
    // stats
    // ---------------------------------------------------------------------------------

    private static int stats(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        CbcGcGasField.FieldStats stats = CbcGcGasField.stats(level);
        boolean enabled = CbcGcConfig.gasFieldEnabled();

        source.sendSuccess(() -> Component.literal("Газовое поле: "
                        + (enabled ? "включено" : "ВЫКЛЮЧЕНО в конфиге")
                        + " · " + level.dimension().location())
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED), false);

        if (stats.cellSize() <= 0) {
            source.sendSuccess(() -> Component.literal(
                    "Поле ещё не создавалось: нет загруженных чанков с газом (нужен игрок в измерении).")
                    .withStyle(ChatFormatting.GRAY), false);
        } else {
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "Ячейки: %d (чанков: %d, выгруженных: %d, размер ячейки: %d бл.)",
                            stats.cells(), stats.chunks(), stats.staleCells(), stats.cellSize()))
                    .withStyle(ChatFormatting.WHITE), false);
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "Объём: %d блоков · суммарная концентрация: %.2f · макс. в ячейке: %.2f (%.0f%%)",
                            stats.blocks(), stats.total(), stats.maxConcentration(),
                            stats.maxConcentration() * 100.0F))
                    .withStyle(ChatFormatting.WHITE), false);
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "Источников в реестре: %d · старейший: %s",
                            stats.sources(), age(stats.oldestSourceAgeTicks())))
                    .withStyle(ChatFormatting.WHITE), false);
            source.sendSuccess(() -> Component.literal("По веществам: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(agentShares(stats.perAgent(), stats.total())), false);
        }

        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                        "Конфиг: обновление %d тиков, ячейка %d бл., радиус %d чанков, бюджет %d ячеек",
                        CbcGcConfig.gasUpdateIntervalTicks(), CbcGcConfig.gasCellSize(),
                        CbcGcConfig.gasActiveRadiusChunks(), CbcGcConfig.gasMaxActiveCellsPerLevel()))
                .withStyle(ChatFormatting.DARK_GRAY), false);
        source.sendSuccess(() -> Component.literal(
                        "Газ хранится только в памяти загруженных чанков: при выгрузке чанка его ячейки удаляются, на диск не пишутся.")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        return stats.cells();
    }

    // ---------------------------------------------------------------------------------
    // top / chunks / here
    // ---------------------------------------------------------------------------------

    private static int top(CommandSourceStack source, int limit) {
        ServerLevel level = source.getLevel();
        List<CbcGcGasField.CellInfo> cells = CbcGcGasField.topCells(level, limit);
        if (cells.isEmpty()) {
            source.sendSuccess(() -> Component.literal("В поле нет газа.").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Топ ячеек по суммарной концентрации:")
                .withStyle(ChatFormatting.AQUA), false);
        for (int i = 0; i < cells.size(); i++) {
            CbcGcGasField.CellInfo cell = cells.get(i);
            BlockPos center = cell.center();
            MutableComponent line = Component.literal("#" + (i + 1) + " ["
                            + center.getX() + ", " + center.getY() + ", " + center.getZ() + "] ")
                    .withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(String.format(Locale.ROOT, "%.2f", cell.total()))
                            .withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(agentShares(cell.agents(), cell.total()));
            if (cell.sourceKnown()) {
                line.append(Component.literal(" · источник " + age(cell.sourceAgeTicks()) + " назад")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            String command = "/cbc_gc gas tp " + center.getX() + " " + center.getY() + " " + center.getZ();
            line.withStyle(style -> style
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.literal("Клик — телепорт к ячейке"))));
            source.sendSuccess(() -> line, false);
        }
        return cells.size();
    }

    private static int chunks(CommandSourceStack source, int limit) {
        ServerLevel level = source.getLevel();
        List<CbcGcGasField.ChunkGasInfo> chunks = CbcGcGasField.topChunks(level, limit);
        if (chunks.isEmpty()) {
            source.sendSuccess(() -> Component.literal("В поле нет газа.").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Топ чанков по суммарной концентрации:")
                .withStyle(ChatFormatting.AQUA), false);
        for (int i = 0; i < chunks.size(); i++) {
            CbcGcGasField.ChunkGasInfo chunk = chunks.get(i);
            MutableComponent line = Component.literal("#" + (i + 1) + " чанк ["
                            + chunk.chunkX() + ", " + chunk.chunkZ() + "] ")
                    .withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(String.format(Locale.ROOT,
                                    "%d яч. / %d бл. · %.2f · ",
                                    chunk.cells(), chunk.blocks(), chunk.total()))
                            .withStyle(ChatFormatting.WHITE))
                    .append(agentName(chunk.dominant()));
            BlockPos hottest = chunk.hottest();
            if (hottest != null) {
                String command = "/cbc_gc gas tp " + hottest.getX() + " " + hottest.getY()
                        + " " + hottest.getZ();
                line.append(Component.literal(" · самая плотная точка ["
                        + hottest.getX() + ", " + hottest.getY() + ", " + hottest.getZ() + "]")
                        .withStyle(ChatFormatting.DARK_GRAY));
                line.withStyle(style -> style
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Клик — телепорт к самой плотной ячейке чанка"))));
            }
            source.sendSuccess(() -> line, false);
        }
        return chunks.size();
    }

    private static int here(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        CbcGcGasField.CellInfo cell = CbcGcGasField.cellAt(level, pos);
        if (cell == null) {
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "В ячейке под ногами [%d, %d, %d] газа нет.",
                            pos.getX(), pos.getY(), pos.getZ()))
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        MutableComponent line = Component.literal("Ячейка ["
                        + cell.origin().getX() + ", " + cell.origin().getY() + ", "
                        + cell.origin().getZ() + "] размер " + cell.size() + ": ")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(String.format(Locale.ROOT, "%.2f", cell.total()))
                        .withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(agentShares(cell.agents(), cell.total()));
        if (cell.sourceKnown()) {
            line.append(Component.literal(" · источник " + age(cell.sourceAgeTicks()) + " назад")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        source.sendSuccess(() -> line, false);
        return 1;
    }

    // ---------------------------------------------------------------------------------
    // sources
    // ---------------------------------------------------------------------------------

    private static int sources(CommandSourceStack source, int radiusChunks) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        ChunkPos center = new ChunkPos(origin);

        Map<String, Integer> counts = new HashMap<>();
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int scanned = 0;
        int skipped = 0;

        for (int cx = center.x - radiusChunks; cx <= center.x + radiusChunks; cx++) {
            for (int cz = center.z - radiusChunks; cz <= center.z + radiusChunks; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    skipped++;
                    continue;
                }
                scanned++;
                LevelChunkSection[] sections = chunk.getSections();
                int minX = cx << 4;
                int minZ = cz << 4;
                for (int index = 0; index < sections.length; index++) {
                    if (!sections[index].maybeHas(state -> !state.getFluidState().isEmpty())) {
                        continue;
                    }
                    int baseY = level.getSectionYFromSectionIndex(index) << 4;
                    for (int y = baseY; y < baseY + 16; y++) {
                        for (int z = minZ; z < minZ + 16; z++) {
                            for (int x = minX; x < minX + 16; x++) {
                                cursor.set(x, y, z);
                                FluidState fluid = chunk.getBlockState(cursor).getFluidState();
                                if (fluid.isEmpty() || !fluid.isSource()) {
                                    continue;
                                }
                                String agent = CbcGcCwaFluids.agentKeyOf(fluid);
                                if (agent == null || CbcGcCwaFluids.agent(agent) == null) {
                                    continue;
                                }
                                counts.merge(agent, 1, Integer::sum);
                                found.add(cursor.immutable());
                            }
                        }
                    }
                }
            }
        }

        int total = found.size();
        int scannedChunks = scanned;
        int skippedChunks = skipped;
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                        "Источники газа в радиусе %d чанков: %d (чанков проверено: %d, выгружено: %d)",
                        radiusChunks, total, scannedChunks, skippedChunks))
                .withStyle(total > 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY), false);
        if (total == 0) {
            return 0;
        }
        source.sendSuccess(() -> Component.literal("По веществам: ")
                .withStyle(ChatFormatting.GRAY)
                .append(agentCounts(counts)), false);

        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        for (int i = 0; i < Math.min(found.size(), MAX_SOURCE_LIST); i++) {
            BlockPos pos = found.get(i);
            MutableComponent line = Component.literal("#" + (i + 1) + " ["
                            + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "] ")
                    .withStyle(ChatFormatting.AQUA);
            FluidState fluid = level.getFluidState(pos);
            line.append(agentName(CbcGcCwaFluids.agentKeyOf(fluid)));
            String command = "/cbc_gc gas tp " + pos.getX() + " " + (pos.getY() + 1) + " " + pos.getZ();
            line.withStyle(style -> style
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.literal("Клик — телепорт над источником"))));
            source.sendSuccess(() -> line, false);
        }
        if (found.size() > MAX_SOURCE_LIST) {
            source.sendSuccess(() -> Component.literal("…и ещё " + (found.size() - MAX_SOURCE_LIST))
                    .withStyle(ChatFormatting.DARK_GRAY), false);
        }
        return total;
    }

    // ---------------------------------------------------------------------------------
    // config
    // ---------------------------------------------------------------------------------

    private static int configList(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Газовый конфиг (применяется сразу и пишется в файл):")
                .withStyle(ChatFormatting.AQUA), false);
        for (CbcGcConfig.GasEntry entry : CbcGcConfig.gasEntries()) {
            source.sendSuccess(() -> Component.literal("  " + entry.key() + " = ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(entry.value()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("  (" + entry.bounds() + ")")
                            .withStyle(ChatFormatting.DARK_GRAY)), false);
        }
        source.sendSuccess(() -> Component.literal(
                        "Изменить: /cbc_gc gas config <ключ> <значение>  ·  что делает ключ: "
                                + "/cbc_gc gas config help")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        return CbcGcConfig.gasEntries().size();
    }

    /**
     * Справка по ключам. Порядок действий при лагах идёт <b>последним</b> сообщением и
     * красным: это предупреждение, а не описание ключа, и в конце его видно после того,
     * как админ прочитал сами ключи.
     */
    private static int configHelp(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
                        "Ключи gas_field: имя = текущее (диапазон) — что делает")
                .withStyle(ChatFormatting.AQUA), false);
        for (CbcGcConfig.GasEntry entry : CbcGcConfig.gasEntries()) {
            source.sendSuccess(() -> Component.literal(entry.key() + " = ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(entry.value()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" (" + entry.bounds() + ") — ")
                            .withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(entry.description())
                            .withStyle(ChatFormatting.GRAY)), false);
        }
        source.sendSuccess(() -> Component.literal(
                        "Пример: /cbc_gc gas config updateIntervalTicks 20")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        source.sendSuccess(() -> Component.literal(
                        "Если лагает — крутить в таком порядке: updateIntervalTicks 10 → 20, "
                                + "maxActiveCellsPerLevel 1024 → 512, particleIntervalTicks 20, "
                                + "activeRadiusChunks 6 → 4, при совсем плохом — enabled false")
                .withStyle(ChatFormatting.RED), false);
        return CbcGcConfig.gasEntries().size() + 1;
    }

    private static int configSet(CommandSourceStack source, String key, String raw) {
        String error = CbcGcConfig.setGas(key, raw);
        if (error != null) {
            source.sendFailure(Component.literal("Газовый конфиг: " + error));
            return 0;
        }
        String applied = CbcGcConfig.gasValue(key);
        boolean adjusted = !sameNumber(raw, applied);
        source.sendSuccess(() -> Component.literal("gas_field." + key + " = " + applied
                        + (adjusted ? " (приведено к допустимому диапазону)" : "")
                        + " — применено и сохранено в cbc_gc-common.toml")
                .withStyle(ChatFormatting.GREEN), true);
        CbcGcMod.LOGGER.info("gas config: {}={} (запрошено {})", key, applied, raw);
        return 1;
    }

    private static boolean sameNumber(String raw, String applied) {
        if (applied == null) {
            return false;
        }
        if (raw.equalsIgnoreCase(applied)) {
            return true;
        }
        try {
            return Double.parseDouble(raw.trim()) == Double.parseDouble(applied.trim());
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    // ---------------------------------------------------------------------------------
    // tp / clear / watch
    // ---------------------------------------------------------------------------------

    private static int teleport(CommandSourceStack source, BlockPos target) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Команда доступна только игроку."));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = target;
        if (pos == null) {
            List<CbcGcGasField.CellInfo> cells = CbcGcGasField.topCells(level, 1);
            if (cells.isEmpty()) {
                source.sendFailure(Component.literal("В поле нет газа — телепортироваться некуда."));
                return 0;
            }
            pos = cells.get(0).center();
        }
        BlockPos destination = pos;
        player.teleportTo(level, destination.getX() + 0.5D, destination.getY() + 0.5D,
                destination.getZ() + 0.5D, player.getYRot(), player.getXRot());
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                        "Телепорт к газу: [%d, %d, %d]",
                        destination.getX(), destination.getY(), destination.getZ()))
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int clear(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int removed = CbcGcGasField.clearGas(level);
        CbcGcMod.LOGGER.info("gas clear: измерение={} удалено ячеек={}",
                level.dimension().location(), removed);
        source.sendSuccess(() -> Component.literal("Газовое поле очищено: удалено ячеек " + removed
                        + ". Блоки жидкости не тронуты — из них газ появится снова.")
                .withStyle(ChatFormatting.GREEN), true);
        return removed;
    }

    private static int watch(CommandSourceStack source, boolean enabled) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Команда доступна только игроку."));
            return 0;
        }
        if (enabled) {
            WATCHERS.add(player.getUUID());
            showWatchLine(player);
            source.sendSuccess(() -> Component.literal("Живая сводка газа: ВКЛ")
                    .withStyle(ChatFormatting.GREEN), false);
        } else {
            WATCHERS.remove(player.getUUID());
            source.sendSuccess(() -> Component.literal("Живая сводка газа: ВЫКЛ")
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int watchStatus(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        boolean enabled = player != null && WATCHERS.contains(player.getUUID());
        source.sendSuccess(() -> Component.literal("Живая сводка газа: "
                + (enabled ? "ВКЛ" : "ВЫКЛ")), false);
        return 1;
    }

    private static void showWatchLine(ServerPlayer player) {
        CbcGcGasField.FieldStats stats = CbcGcGasField.stats(player.serverLevel());
        if (stats.cellSize() <= 0 || stats.cells() == 0) {
            player.displayClientMessage(Component.literal("Газ: поле пусто")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        String dominant = null;
        float best = -1.0F;
        for (Map.Entry<String, Float> entry : stats.perAgent().entrySet()) {
            if (entry.getValue() > best) {
                best = entry.getValue();
                dominant = entry.getKey();
            }
        }
        String agentKey = dominant;
        player.displayClientMessage(Component.literal("Газ: ")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(String.format(Locale.ROOT,
                                "%d яч. / %d бл. · макс %.2f",
                                stats.cells(), stats.blocks(), stats.maxConcentration()))
                        .withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(agentKey == null ? Component.literal("—") : agentName(agentKey))
                .append(Component.literal(" " + percent(best, stats.total()))
                        .withStyle(ChatFormatting.GRAY)), true);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (WATCHERS.isEmpty()) {
            return;
        }
        if (++watchTick % WATCH_INTERVAL_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (WATCHERS.contains(player.getUUID())) {
                showWatchLine(player);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WATCHERS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        WATCHERS.clear();
        watchTick = 0;
    }

    // ---------------------------------------------------------------------------------
    // Formatting
    // ---------------------------------------------------------------------------------

    private static int help(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("/cbc_gc gas — отладка газового поля")
                .withStyle(ChatFormatting.AQUA), false);
        source.sendSuccess(() -> Component.literal(
                "stats · top [n] · chunks [n] · here · sources [radius] · tp [pos] · "
                        + "config [help|key value] · clear · watch on|off")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static Component agentName(String key) {
        if (key == null) {
            return Component.literal("—").withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable("gas.cbc_gc." + key).withStyle(ChatFormatting.GOLD);
    }

    private static Component agentShares(Map<String, Float> agents, float total) {
        if (agents.isEmpty() || total <= 0.0F) {
            return Component.literal("—").withStyle(ChatFormatting.GRAY);
        }
        List<Map.Entry<String, Float>> entries = new ArrayList<>(agents.entrySet());
        entries.sort(Map.Entry.<String, Float>comparingByValue().reversed());
        MutableComponent result = Component.empty();
        int shown = 0;
        for (Map.Entry<String, Float> entry : entries) {
            if (shown >= 4) {
                result.append(Component.literal(", …").withStyle(ChatFormatting.DARK_GRAY));
                break;
            }
            if (shown > 0) {
                result.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
            }
            result.append(agentName(entry.getKey()))
                    .append(Component.literal(String.format(Locale.ROOT, " %.2f (%.0f%%)",
                                    entry.getValue(), entry.getValue() * 100.0F / total))
                            .withStyle(ChatFormatting.GRAY));
            shown++;
        }
        return result;
    }

    private static Component agentCounts(Map<String, Integer> counts) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        MutableComponent result = Component.empty();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                result.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
            }
            result.append(agentName(entries.get(i).getKey()))
                    .append(Component.literal(" " + entries.get(i).getValue())
                            .withStyle(ChatFormatting.GRAY));
        }
        return result;
    }

    private static String percent(float value, float total) {
        if (total <= 0.0F) {
            return "";
        }
        return String.format(Locale.ROOT, "%.0f%%", value * 100.0F / total);
    }

    /** «12 с» / «3.4 мин» / «—», если источника ещё не было. */
    private static String age(long ticks) {
        if (ticks < 0L) {
            return "—";
        }
        long seconds = ticks / 20L;
        if (seconds < 120L) {
            return seconds + " с";
        }
        return String.format(Locale.ROOT, "%.1f мин", seconds / 60.0D);
    }
}
