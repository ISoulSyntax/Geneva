package net.mcreator.cbcgc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcReactiveAgentBlock;
import net.mcreator.cbcgc.fluid.CbcGcRandomWind;
import net.mcreator.cbcgc.fluid.CbcGcWind;

import java.util.Locale;

/**
 * Служебные команды мода.
 *
 * <h2>Зачем нужна чистка</h2>
 * <p>Горящий напалм горел, пока его не сольют ведром, — так он и задумывался. Потом горение
 * стало конечным: {@link CbcGcReactiveAgentBlock#BURN_OUT_TICKS} минуты, после которых
 * вещество уходит само. Но в мире, где игрок уже играл, остались лужи, подожжённые прежней
 * версией, у которых нет отложенного тика выгорания: их никто не планировал, и погаснуть
 * им больше нечему. Такие лужи горят до сих пор и кончиться не могут.
 *
 * <p>Очистить их вручную нечем: блок-лужа неразрушим и заменяемый, то есть ни сломать,
 * ни залить его нельзя. Остаётся либо команда, либо правка чанков на диске, и второе куда
 * рискованнее: чанк пишется не вручную, а через код игры, со всеми её отметками о
 * пересчёте соседей, света и жидкостей. Команда делает ровно то же, но правильно.
 *
 * <p>Убираются только горящие лужи, а не все. Холодный напалм — это игровое добро: он лежит
 * на земле, им пользуются, и сносить его вместе с мусором было бы уничтожением имущества
 * игрока без спроса.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID)
public class CbcGcCommands {

    /**
     * Радиус в чанках по умолчанию.
     *
     * <p>Чистка проходит по подгруженным чанкам в квадрате вокруг игрока, и радиус выбран
     * так, чтобы накрыть всё, где игрок что-то строил, не подгружая полкарты: 25 чанков в
     * сторону — это 400 блоков, и на такой площади разбросанный по миру напалм уже
     * практически не встречается. Этого хватает и быстро: пустые секции отсекаются по
     * палитре, а не обходом всех блоков.
     */
    private static final int DEFAULT_RADIUS_CHUNKS = 25;

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cbc_gc")
            .then(Commands.literal("purge_napalm")
                .requires(source -> source.hasPermission(2))
                .executes(context -> purge(context.getSource(), DEFAULT_RADIUS_CHUNKS))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                    .executes(context -> purge(context.getSource(),
                        IntegerArgumentType.getInteger(context, "radius")))))
            .then(Commands.literal("wind")
                .then(Commands.literal("set")
                    .requires(source -> source.hasPermission(2))
                    .then(windDirection("south", 0.0D, 1.0D))
                    .then(windDirection("southeast", 1.0D, 1.0D))
                    .then(windDirection("east", 1.0D, 0.0D))
                    .then(windDirection("northeast", 1.0D, -1.0D))
                    .then(windDirection("north", 0.0D, -1.0D))
                    .then(windDirection("northwest", -1.0D, -1.0D))
                    .then(windDirection("west", -1.0D, 0.0D))
                    .then(windDirection("southwest", -1.0D, 1.0D)))
                .then(Commands.literal("clear")
                    .requires(source -> source.hasPermission(2))
                    .executes(context -> clearWind(context.getSource())))
                .then(Commands.literal("get")
                    .executes(context -> getWind(context.getSource())))
                .then(Commands.literal("random")
                    .then(Commands.literal("on")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> enableRandomWind(context.getSource())))
                    .then(Commands.literal("off")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> disableRandomWind(context.getSource())))
                    .then(Commands.literal("status")
                        .executes(context -> randomWindStatus(context.getSource()))))));
        // Второй корень с тем же именем: brigadier сливает литералы, поэтому дерево
        // газовой отладки можно держать в отдельном классе, не раздувая этот.
        dispatcher.register(Commands.literal("cbc_gc").then(CbcGcGasDebugCommands.build()));
        dispatcher.register(Commands.literal("cbc_gc").then(CbcGcFlamethrowerCommands.build()));
        dispatcher.register(Commands.literal("cbc_gc").then(CbcGcBioDebugCommands.build()));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack>
    windDirection(String name, double x, double z) {
        return Commands.literal(name)
                .then(Commands.argument("strength",
                        DoubleArgumentType.doubleArg(0.0D, CbcGcWind.MAX_STRENGTH))
                    .executes(context -> setWind(context.getSource(), x, z,
                        DoubleArgumentType.getDouble(context, "strength"))));
    }

    private static int setWind(CommandSourceStack source, double x, double z, double strength) {
        ServerLevel level = source.getLevel();
        CbcGcRandomWind.disable(level);
        CbcGcWind.Wind wind = CbcGcWind.set(level, x, 0.0D, z, strength);
        if (wind.isCalm()) {
            source.sendSuccess(() -> Component.literal("Wind cleared"), true);
        } else {
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "Wind: %s (%.2f)", wind.directionKey(), wind.strength())), true);
        }
        return 1;
    }

    private static int clearWind(CommandSourceStack source) {
        CbcGcRandomWind.disable(source.getLevel());
        CbcGcWind.clear(source.getLevel());
        source.sendSuccess(() -> Component.literal("Wind cleared"), true);
        return 1;
    }

    private static int getWind(CommandSourceStack source) {
        CbcGcWind.Wind wind = CbcGcWind.get(source.getLevel());
        boolean random = CbcGcRandomWind.isEnabled(source.getLevel());
        if (wind.isCalm()) {
            source.sendSuccess(() -> Component.literal("Wind: calm (random: "
                    + (random ? "on" : "off") + ")"), false);
        } else {
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "Wind: %s (%.2f) (random: %s)", wind.directionKey(), wind.strength(),
                    random ? "on" : "off")), false);
        }
        return 1;
    }

    private static int enableRandomWind(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        CbcGcRandomWind.enable(level);
        CbcGcWind.Wind wind = CbcGcWind.get(level);
        source.sendSuccess(() -> Component.literal("Random wind: on; current: "
                + wind.directionKey() + " (" + String.format(Locale.ROOT, "%.2f",
                wind.strength()) + ")"), true);
        return 1;
    }

    private static int disableRandomWind(CommandSourceStack source) {
        CbcGcRandomWind.disable(source.getLevel());
        source.sendSuccess(() -> Component.literal("Random wind: off"), true);
        return 1;
    }

    private static int randomWindStatus(CommandSourceStack source) {
        boolean enabled = CbcGcRandomWind.isEnabled(source.getLevel());
        source.sendSuccess(() -> Component.literal("Random wind: "
                + (enabled ? "on" : "off")), false);
        return 1;
    }

    private static int purge(CommandSourceStack source, int radiusChunks) {
        ServerLevel level = source.getLevel();
        ChunkPos centre = new ChunkPos(BlockPos.containing(source.getPosition()));

        int scannedChunks = 0;
        int removed = 0;
        for (int cx = centre.x - radiusChunks; cx <= centre.x + radiusChunks; cx++) {
            for (int cz = centre.z - radiusChunks; cz <= centre.z + radiusChunks; cz++) {
                scannedChunks++;
                removed += purgeChunk(level, cx, cz);
            }
        }

        // Помечать чанки на сохранение не нужно: Level#setBlock делает это сам, ровно так же,
        // как для любого блока, поставленного игроком.
        int scanned = scannedChunks;
        int found = removed;
        CbcGcMod.LOGGER.info("purge_napalm: чанков={} удалено горящих луж={}", scanned, found);
        source.sendSuccess(() -> Component.literal(
            "Проверено чанков: " + scanned + ", удалено горящих луж: " + found), true);
        return found;
    }

    /**
     * Вычищает горящий напалм из одного чанка.
     *
     * <p>Сначала спрашивается палитра секции, а не обходятся её блоки. В чанке по вертикали
     * около четырёхсот секций, из которых горящий напалм лежит в двух-трёх: обход всех
     * блоков ради двух-трёх нашёдшихся — это сто тысяч пустых чтений на чанк.
     * {@code maybeHas} смотрит только те состояния, которые реально встречаются в секции,
     * а у воздуха их ровно одно.
     */
    private static int purgeChunk(ServerLevel level, int chunkX, int chunkZ) {
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        LevelChunkSection[] sections = chunk.getSections();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        int minX = chunkX << 4;
        int minZ = chunkZ << 4;

        int removed = 0;
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            if (!sections[sectionIndex].maybeHas(CbcGcCommands::isBurningNapalm)) {
                continue;
            }
            int baseY = level.getSectionYFromSectionIndex(sectionIndex) << 4;
            for (int y = baseY; y < baseY + 16; y++) {
                for (int z = minZ; z < minZ + 16; z++) {
                    for (int x = minX; x < minX + 16; x++) {
                        cursor.set(x, y, z);
                        if (!isBurningNapalm(chunk.getBlockState(cursor))) {
                            continue;
                        }
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 3);
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    /**
     * Ровно то, что вычищается: горящий напалм.
     *
     * <p>Нитроглицерин сюда не попадает намеренно. Он не горит, а детонирует, и его блок
     * исчезает сам в момент взрыва — «зависшего» нитроглицерина не бывает. Холодный напалм
     * не трогается по другой причине: он не мусор, а имущество игрока.
     */
    private static boolean isBurningNapalm(BlockState state) {
        return state.getBlock() instanceof CbcGcReactiveAgentBlock block
            && "napalm".equals(block.agentKey())
            && state.getValue(CbcGcReactiveAgentBlock.BURNING);
    }

    private CbcGcCommands() {
    }
}
