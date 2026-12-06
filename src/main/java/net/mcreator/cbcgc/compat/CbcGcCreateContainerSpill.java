package net.mcreator.cbcgc.compat;

import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.mcreator.cbcgc.CbcGcMod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Из сосуда, в котором лежит наше вещество, при разрушении сосуда оно выливается на его место.
 *
 * <p>Сосуд — это любой блок с блок-сущностью, отдающей {@code Capabilities.FluidHandler.BLOCK}:
 * и бак Create, и его двойник, и всё, что ещё Create или другой мод построит на той же
 * возможности. Проверка не по названию блока, а по возможности — единственный способ не
 * перечислить вручную все сосуды, которых ещё не существует.
 *
 * <p>Оговорка, без которой правило врёт: у многосегментного бака стопка состоит из
 * нескольких блоков, а хранит вещество один. Capability отдаёт содержимое хранителя из
 * <i>любой</i> клетки стопки, поэтому «в этой клетке что-то есть» через возможность не
 * спрашивается — см. подробности в {@link #spillFrom}.
 *
 * <h2>Почему событий три, а не одно</h2>
 * <p>События «блок удалён» в NeoForge нет: {@code BlockEvent} знает только о попытке сломать,
 * а {@code onRemove} у чужого блока переопределить нельзя, не меняя чужой мод. Поэтому
 * перечислены все три способа, которыми в игре сносят сосуд:
 * <ul>
 *   <li>{@link BlockEvent.BreakEvent} — кирка, топор, всё, чем игрок ломает руками;</li>
 *   <li>{@link PlayerInteractEvent.RightClickBlock} — гаечный ключ. Ключ Create работает
 *       через {@code WrenchEventHandler} на этом самом событии, поэтому ловить надо именно его,
 *       а не {@code BreakEvent}: разборки ключом блок не делает;</li>
 *   <li>{@link ExplosionEvent.Detonate} — взрыв любого источника, включая снаряды
 *       Create: Big Cannons.</li>
 * </ul>
 *
 * <h2>Почему вещество надо забирать из сосуда, а не просто класть на землю</h2>
 * <p>Это и был дюп, и дюп ровно в ту же величину, в которую он выглядел: плюс одно ведро.
 *
 * <p>Create при разрушении мультиблока <b>сам</b> вычитает из бака ёмкость одной клетки за
 * каждую сломанную клетку. В {@code ConnectivityHandler#splitMultiAndInvalidate} читается
 * {@code getTankSize(0)} и следом {@code stack.shrink(...)} — то есть минус тысячу
 * миллибабеллей на блок. Разлив, который ничего не забирает, ровно компенсирует эту минус-веду:
 * круг «сломал клетку — собрал лужу в ведро — поставил клетку обратно» возвращал вещество
 * в бак целиком, и количество в мире не менялось никогда.
 *
 * <p>Отсюда правило: сколько миллибабеллей кладётся на землю, столько же уходит из
 * сосуда, плюс {@link #SPILL_LOSS_MB} на сам факт разрушения. Забирается
 * {@link #SPILL_LOSS_MB + #SOURCE_BLOCK_MB}, а на землю кладётся одна лужа. Всё, что не
 * поместилось в остаток, теряется: разлитое вещество растекается, брызгается и частично
 * испаряется, и ровно поэтому разрушение сосуда обходится в два ведра.
 *
 * <h2>Почему забор немедленный, а постановка отложена</h2>
 * <p>Забрать надо сейчас, пока сосуд жив: через тик блока уже нет, а блок-сущность стопки
 * могла бы оказаться и на месте — тогда из неё уже нечего брать. Create переносит жидкость
 * при разрыве стопки по тому же объекту бака, так что вычет, сделанный до разрушения,
 * в любом случае попадает в уцелевшую часть стопки и в её содержимое.
 *
 * <p>А поставить надо позже: во всех трёх событиях мир ещё не изменился, сосуд ещё стоит,
 * и лужа на месте сосуда либо не встанет, либо снесёт сосуд вместо того, чтобы заступить его
 * место. Ещё одна причина — отменяемость: {@link BlockEvent.BreakEvent} игрок может отменить,
 * и лужа, поставленная до отмены, осталась бы в мире навсегда, из ниоткуда.
 *
 * <p>Отсюда и возврат: если через тик на месте сосуда не оказалось пустоты — ломание отменили
 * или гаечный ключ только повернул блок, — забранное возвращается обратно. Иначе отмена
 * ломания стоила бы игроку вещества из ниоткуда.
 */
@EventBusSubscriber
public final class CbcGcCreateContainerSpill {

    /** Ключ Create — гаечный ключ. Сверяется по реестру, чтобы не тянуть класс Create. */
    private static final ResourceLocation WRENCH =
        ResourceLocation.fromNamespaceAndPath("create", "wrench");

    /**
     * Сосуды, из которых разливаться нечему по существу, а не по пустоте.
     *
     * <p>Творческий бак Create отдаёт бесконечную стопку: его содержимое не убывает при
     * извлечении, то есть разливать нечего, сколько его ни вынимай. Это отличается от полного
     * обычного бака, и по одному {@code getAmount()} это не различить — у обоих тысячи
     * миллибабеллей.
     */
    private static final ResourceLocation CREATIVE_TANK =
        ResourceLocation.fromNamespaceAndPath("create", "creative_fluid_tank");

    /**
     * Во столько миллибабеллей обходится разрушение сосуда.
     *
     * <p>Это не «для баланса», а цена разрушения: вскрыть сосуд, вычерпать, вымыть, и вещество
     * при этом теряется. Величина выбрана так, чтобы круг «залил — сломал — собрал — поставил —
     * залил» был гарантированно убыточным при любой ёмкости бака, включая самый маленький.
     */
    private static final int SPILL_LOSS_MB = 2000;

    /**
     * Миллибабеллей в одном блоке-источнике, то есть в одном ведре.
     *
     * <p>Столько же, сколько даёт источник в {@code FlowingFluid#getAmount} и столько же,
     * сколько кладёт в ведро {@code LiquidBlock#pickupBlock}: тот берёт жидкость только с
     * блока уровня 0, то есть с источника, и половинный уровень в ведро не собирается.
     * Поэтому и потеря, и остаток считаются целыми ведрами, а не миллибабеллями.
     */
    private static final int SOURCE_BLOCK_MB = 1000;

    /** Игрок сломал сосуд руками: содержимое выливается на его месте. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            remember(level, event.getPos());
        }
    }

    /**
     * Кто-то тронул сосуд гаечным ключом.
     *
     * <p>Событие ловится на любой правый клик по блоку, поэтому сначала проверяется предмет в
     * руке: иначе проверка шла бы на каждом клике в игре. Проверка содержимого отложена
     * на тик, так что ничего страшного, если ключ блок не снёс — сосуд окажется на месте,
     * вещество вернётся, а лужи не будет.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!isWrench(event.getItemStack())) {
            return;
        }
        remember(level, event.getPos());
    }

    /**
     * Взрыв задел сосуд: содержимое выливается на его месте.
     *
     * <p>Взрыв сносит сосуд уже после этого события, поэтому постановка откладывается на тик —
     * см. объяснение в начале класса.
     */
    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Spill> spills = null;
        Set<IFluidHandler> counted = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos pos : event.getAffectedBlocks()) {
            Spill spill = spillFrom(level, pos, counted);
            if (spill == null) {
                continue;
            }
            if (spills == null) {
                spills = new ArrayList<>();
            }
            spills.add(spill);
        }
        if (spills != null) {
            flush(level, spills);
        }
    }

    /**
     * Забирает из сосуда на этом месте то, что должно вылиться, и назначает постановку лужи.
     *
     * <p>Читается и забирается именно сейчас, а не через тик: через тик сосуда уже нет, а
     * содержимое было важно до его разрушения.
     *
     * <p>Сосуд тут заведомо один, поэтому счётчик стопок не нужен и передаётся {@code null}.
     * Раньше вместо него передавался пустой неизменяемый набор, и попытка добавить в него
     * обработчик падала с {@code UnsupportedOperationException} — шина событий глотает
     * исключение из обработчика молча, разлив не происходил никогда, и всё выглядело так,
     * будто он сломан.
     */
    private static void remember(ServerLevel level, BlockPos pos) {
        Spill spill = spillFrom(level, pos, null);
        if (spill == null) {
            return;
        }
        List<Spill> single = new ArrayList<>(1);
        single.add(spill);
        flush(level, single);
    }

    /**
     * Вынимает из сосуда по этому месту порцию, которая должна вылиться, либо отвечает, что
     * выливаться нечему.
     *
     * <p>Вопрос для многосегментного бака состоит из трёх частей, и нужны все три:
     * <ul>
     *   <li>наше ли вещество и есть ли оно в сосуде вообще — иначе пустой бак ничего не течёт;</li>
     *   <li>доходит ли оно <b>до сломанной клетки</b> — иначе сломанный верхний блок, над
     *       которым пустота, ничего не выливает;</li>
     *   <li>хватает ли вещества на лужу после потери — иначе одиночный бак не течёт вовсе.</li>
     * </ul>
     *
     * <h2>Почему capability нельзя спрашивать «есть ли здесь жидкость»</h2>
     * <p>Capability {@code FluidHandler.BLOCK} у любого блока стопки отдаёт содержимое
     * <b>контроллера</b>: {@code FluidTankBlockEntity#handlerForCapability()} для
     * не-контроллера возвращает обработчик контроллера, где и хранится вся ёмкость стопки.
     * Так что через capability можно узнать «есть ли вещество в стопке», но нельзя узнать
     * «есть ли оно в этой клетке» — это разные вопросы, и на стопке Create
     * {@code getCapacity()} один на все девяносто блоков, а не на клетку.
     *
     * <h2>Откуда берётся высота заливки</h2>
     * <p>Ёмкость Create считается слоями: {@code getCapacityMultiplier()} на клетку, всего
     * {@code width² × height × getCapacityMultiplier()} на стопку. Один слой снизу — это
     * {@code width²} клеток. Зная, сколько вещества в стопке, можно посчитать, сколько слоёв
     * оно занимает, и сравнить с тем, на какой высоте стоял сломанный блок.
     *
     * <p>Сломать нижний слой залитого бака — вещество вытечет, это и есть смысл сосуда.
     * Сломать верхний блок, над которым пустота, — не вытечет ничего: сломали воздух.
     * Ошибка с прошлой попытки была именно в этом — проверка контроллера отвечала на
     * вопрос «хранит ли вещество эта клетка», а в стопке Create хранит только он, и
     * нижние блоки перестали выпускать вещество наружу.
     *
     * @param counted сосуды этой стопки, уже слитые в этом же событии; {@code null}, если
     *                событие задевает заведомо один сосуд и считать нечего
     */
    private static Spill spillFrom(Level level, BlockPos pos, Set<IFluidHandler> counted) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return null;
        }
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        if (blockId == null || CREATIVE_TANK.equals(blockId)) {
            return null;
        }
        // Чаши разливает CbcGcCreateBasinSpill — у них другие правила выбора вещества
        // (выливается ровно один тип по количеству), и без этой проверки сработали бы оба
        // обработчика сразу: двойной забор из чаши и две лужи на месте.
        if (level.getBlockState(pos).getBlock() instanceof BasinBlock) {
            return null;
        }
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (handler == null || handler.getTanks() <= 0) {
            return null;
        }
        FluidStack stack = handler.getFluidInTank(0);
        if (stack == null || stack.isEmpty() || stack.getAmount() <= 0) {
            return null;
        }
        Fluid fluid = stack.getFluid();
        ResourceLocation fluidId = BuiltInRegistries.FLUID.getKey(fluid);
        if (fluidId == null || !CbcGcMod.MODID.equals(fluidId.getNamespace())) {
            return null;
        }
        if (!reaches(pos, be, handler, stack.getAmount())) {
            return null;
        }
        // Одна стопка за событие сливается один раз: взрыв задевает все её блоки сразу,
        // а лужа всё равно получается одна, и вычитать из бака девяносто вёдер за раз нельзя.
        if (counted != null && !counted.add(handler)) {
            return null;
        }
        int drain = Math.min(stack.getAmount(), SPILL_LOSS_MB + SOURCE_BLOCK_MB);
        if (drain < SOURCE_BLOCK_MB) {
            return null;
        }
        FluidStack taken = handler.drain(drain, IFluidHandler.FluidAction.EXECUTE);
        if (taken.getAmount() < SOURCE_BLOCK_MB) {
            // сосуд не отдал столько, сколько показал, — возвращаем назад и не лужим
            if (!taken.isEmpty()) {
                handler.fill(taken, IFluidHandler.FluidAction.EXECUTE);
            }
            return null;
        }
        return new Spill(pos.immutable(), handler, fluid, taken.getAmount());
    }

    /**
     * Дотягивается ли вещество в стопке до сломанной клетки.
     *
     * <p>Для одиночного сосуда ответ всегда «да»: он и есть стопка высотой в один блок,
     * и сломанный блок по определению тот, в котором вещество.
     *
     * <p>Для стопки считается количество залитых слоёв и сравнивается с высотой сломанной
     * клетки над нижним блоком стопки. Нижний блок стопки — это контроллер: Create
     * ставит баки снизу вверх, и контроллер всегда в основании.
     *
     * <p>Ёмкость одного слоя берётся из самого сосуда, делением общей на высоту, а не
     * умножением ширины на тысячу: конфиг Create меняет ёмкость бака, и зашитое число
     * разошлось бы с сервером, где игрок её менял.
     *
     * <p>Все величины целочисленные и положительные — иначе деление на ноль. На стопке
     * без контроллера (полуразобранная) вещество не разливается: неизвестно, где низ,
     * и ошибиться здесь хуже, чем промолчать.
     */
    private static boolean reaches(BlockPos pos, BlockEntity be, IFluidHandler handler, int amount) {
        if (!(be instanceof IMultiBlockEntityContainer multiBlock) || multiBlock.isController()) {
            return true;
        }
        BlockEntity controllerBe = multiBlock.getControllerBE();
        if (controllerBe == null) {
            return false;
        }
        int height = heightOf(multiBlock);
        if (height <= 0) {
            return false;
        }
        int capacity = handler.getTankCapacity(0);
        if (capacity <= 0) {
            return false;
        }
        int perLayer = Math.max(1, capacity / height);
        int layers = (amount + perLayer - 1) / perLayer;
        int fromBottom = pos.getY() - controllerBe.getBlockPos().getY();
        return fromBottom < layers;
    }

    /**
     * Высота стопки в блоках, из объявленного ею размера.
     *
     * <p>Спрашивается у самого блока, а не выводится из вместимости: стопка Create
     * объявляет свою высоту полем, и это единственное место, где высота известна точно.
     * Деление ёмкости на тысячу её бы восстановило, но только если конфиг не менялся.
     */
    private static int heightOf(IMultiBlockEntityContainer multiBlock) {
        return multiBlock.getHeight();
    }

    /**
     * Ставит лужи из списка — одной отложенной задачей, а не по задаче на сосуд.
     *
     * <p>Взрыв задевает сосудов сколько угодно, и задача на каждый из них означала бы ещё и
     * очередь из сотни однотиковых работ на один и тот же пустой тик.
     */
    private static void flush(ServerLevel level, Collection<Spill> spills) {
        CbcGcMod.queueServerWork(1, () -> {
            for (Spill spill : spills) {
                if (level.isLoaded(spill.pos()) && level.getBlockState(spill.pos()).isAir()) {
                    place(level, spill.pos(), spill.fluid());
                } else {
                    spill.refund();
                }
            }
        });
    }

    /**
     * Ставит лужи вещества на месте бывшего сосуда.
     *
     * <p>Ставится только в воздух, и это не формальность: сосуд мог снести не только взрыв или
     * игрок, но и поршень, или за один тик после разрушения на место мог встать другой блок.
     * Заливать чужой блок веществом, которого в нём не было, — неверно.
     */
    private static void place(ServerLevel level, BlockPos pos, Fluid fluid) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) {
            return;
        }
        BlockState puddle = fluid.defaultFluidState().createLegacyBlock();
        level.setBlock(pos, puddle, Block.UPDATE_ALL);
    }

    /** Ключ ли это Create, а не какой-нибудь другой инструмент с похожим названием. */
    private static boolean isWrench(ItemStack stack) {
        return !stack.isEmpty() && stack.is(BuiltInRegistries.ITEM.get(WRENCH));
    }

    /**
     * Один разлив: откуда он, что в него вылилось и сколько вещества забрано из сосуда.
     *
     * <p>Сосуд здесь хранится живым объектом, а не только позицией: забор уже произошёл, и
     * возвращать вещество приходится именно в него. Позиция после разрушения ни о чём
     * не говорит — блока там может уже не быть вовсе.
     */
    private static final class Spill {

        private final BlockPos pos;
        private final IFluidHandler handler;
        private final Fluid fluid;
        private final int drained;

        Spill(BlockPos pos, IFluidHandler handler, Fluid fluid, int drained) {
            this.pos = pos;
            this.handler = handler;
            this.fluid = fluid;
            this.drained = drained;
        }

        BlockPos pos() {
            return pos;
        }

        Fluid fluid() {
            return fluid;
        }

        /**
         * Возвращает вещество в сосуд, когда лужа не была поставлена.
         *
         * <p>Так устроен отказ от разлива: ломание отменили, ключ только повернул блок,
         * или за один тик на место встал чужой блок. Во всех трёх случаях сосуд уцелел,
         * и забирать из него было незачем.
         */
        void refund() {
            handler.fill(new FluidStack(fluid, drained), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private CbcGcCreateContainerSpill() {
    }
}