package net.mcreator.cbcgc.compat;

import com.simibubi.create.content.processing.basin.BasinBlock;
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
 * Из чаши Create (Basin) при разрушении выливается наше вещество.
 *
 * <h2>Правила выбора</h2>
 * <p>Чаша в отличие от бака может держать несколько веществ разом — у нашей алюминиевой чаши
 * это два танка, {@code inputTank} и {@code outputTank}, свёрнутые в
 * {@code CombinedTankWrapper}, так что разные жидкости мирно сосуществуют. Поэтому
 * выбирается <b>одно</b> вещество, а не то, которое просто лежит:
 * <ul>
 *   <li>кандидат — вещество, которого в чаше <b>не меньше ведра</b>
 *       ({@link #SOURCE_BLOCK_MB}, то есть строго больше 999 мБ);</li>
 *   <li>если кандидатов несколько — выливается то, которого <b>больше</b>;</li>
 *   <li>если количества равны — выливается то, чьё имя в реестре <b>выше по алфавиту</b>,
 *       то есть отбирается наибольшая строка {@code cbc_gc:...} (Z &gt; A).</li>
 * </ul>
 *
 * <h2>Почему вещество не забирается из чаши</h2>
 * <p>В отличие от бака Create, чаша <b>одноблочная</b> структура: её разрушение сносит её
 * целиком, и всё, что в ней лежало, пропадает само собой. Забирать вещество из неё
 * специально незачем — оно и так уходит вместе с блоком. Поэтому здесь нет ни вычета
 * из ёмкости, ни возврата при отмене ломания: разлив ничего не меняет, а просто кладёт
 * лужу на место разрушенной чаши.
 *
 * <p>Следствие — из чаши не выливается ничего, кроме одного блока-источника на 1000 мБ,
 * сколько бы вещества в ней ни было. Это и задумано: чаша не резервуар, а посуда.
 *
 * <h2>Почему лужа ставится через тик</h2>
 * <p>Во всех трёх событиях мир ещё не изменился и чаша ещё стоит, а поставить вещество
 * поверх неё — значит залить чужой блок и снести его вместо того, чтобы заступить его место.
 * Отложенная постановка работает и как защита от отмены ломания: если чаша уцелела
 * (ломание отменили или ключ только её тронул), на её месте не пусто, и лужа не ставится.
 */
@EventBusSubscriber
public final class CbcGcCreateBasinSpill {

    /** Ключ Create — гаечный ключ. Сверяется по реестру, чтобы не тянуть класс Create. */
    private static final ResourceLocation WRENCH =
        ResourceLocation.fromNamespaceAndPath("create", "wrench");

    /**
     * Миллибабеллей в одном блоке-источнике, то есть в одном ведре.
     *
     * <p>Это же число — порог кандидата: выливается то, чего не меньше ведра, а не то,
     * чего строго больше ведра. Строгое «больше» здесь означало бы, что обычное ведро,
     * вылитое в чашу, не даёт ничего, — а вылитое ведро это ровно 1000 мБ.
     */
    private static final int SOURCE_BLOCK_MB = 1000;

    /** Игрок сломал чашу руками. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            remember(level, event.getPos());
        }
    }

    /**
     * Чашу тронули гаечным ключом.
     *
     * <p>Событие ловится на любой правый клик по блоку, поэтому сначала проверяется предмет
     * в руке. Содержимое не забирается, так что ошибиться тут нечем: ключ, который чашу
     * не снёс, через тик обнаружит её на месте и ничего не поставит.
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
     * Взрыв задел чашу.
     *
     * <p>Взрыв сносит чашу уже после этого события, поэтому постановка откладывается на тик.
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
     * Выбирает из чаши вещество, которому следует вылиться, либо отвечает, что выливаться нечему.
     *
     * @param counted чаши этой стопки, уже слитые в этом же событии; {@code null}, если
     *                событие задевает заведомо одну чашу и считать нечего
     */
    private static Spill spillFrom(Level level, BlockPos pos, Set<IFluidHandler> counted) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return null;
        }
        // Только чаши: у них свой порядок выбора вещества. Бак Create — не чаша, его
        // разливает CbcGcCreateContainerSpill, и без этой проверки оба обработчика
        // сработали бы на одном событии и поставили две лужи на месте одного блока.
        if (!(level.getBlockState(pos).getBlock() instanceof BasinBlock)) {
            return null;
        }
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (handler == null || handler.getTanks() <= 0) {
            return null;
        }
        if (counted != null && !counted.add(handler)) {
            return null;
        }
        int tanks = handler.getTanks();
        Candidate best = null;
        for (int i = 0; i < tanks; i++) {
            FluidStack stack = handler.getFluidInTank(i);
            if (stack == null || stack.isEmpty() || stack.getAmount() < SOURCE_BLOCK_MB) {
                continue;
            }
            Fluid fluid = stack.getFluid();
            ResourceLocation fluidId = BuiltInRegistries.FLUID.getKey(fluid);
            if (fluidId == null || !CbcGcMod.MODID.equals(fluidId.getNamespace())) {
                continue;
            }
            Candidate candidate = new Candidate(fluid, fluidId, stack.getAmount());
            if (best == null || beats(candidate, best)) {
                best = candidate;
            }
        }
        if (best == null) {
            return null;
        }
        return new Spill(pos.immutable(), best.fluid);
    }

    /**
     * Кандидат лучше текущего выбора: вещества больше — лучше, при равном количестве —
     * выше по алфавиту.
     */
    private static boolean beats(Candidate candidate, Candidate best) {
        if (candidate.amount != best.amount) {
            return candidate.amount > best.amount;
        }
        ResourceLocation a = candidate.fluidId;
        ResourceLocation b = best.fluidId;
        if (a == null || b == null) {
            return a != null;
        }
        return a.compareTo(b) > 0;
    }

    /**
     * Ставит лужи из списка — одной отложенной задачей, а не по задаче на чашу.
     *
     * <p>Взрыв задевает чаш сколько угодно, и задача на каждую из них означала бы ещё и
     * очередь из сотни однотиковых работ на один и тот же пустой тик.
     */
    private static void flush(ServerLevel level, Collection<Spill> spills) {
        CbcGcMod.queueServerWork(1, () -> {
            for (Spill spill : spills) {
                place(level, spill.pos(), spill.fluid());
            }
        });
    }

    /**
     * Ставит лужу вещества на месте бывшей чаши.
     *
     * <p>Ставится только в воздух, и это не формальность: чашу могли снести не только
     * взрыв или игрок, но и поршень, либо за тик после разрушения на её месте мог встать
     * другой блок. Заливать чужой блок веществом, которого в нём не было, — неверно.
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

    /** Найденное вещество-кандидат. */
    private static final class Candidate {

        private final Fluid fluid;
        private final ResourceLocation fluidId;
        private final int amount;

        Candidate(Fluid fluid, ResourceLocation fluidId, int amount) {
            this.fluid = fluid;
            this.fluidId = fluidId;
            this.amount = amount;
        }
    }

    /** Один разлив: откуда он и что в него вылилось. */
    private static final class Spill {

        private final BlockPos pos;
        private final Fluid fluid;

        Spill(BlockPos pos, Fluid fluid) {
            this.pos = pos;
            this.fluid = fluid;
        }

        BlockPos pos() {
            return pos;
        }

        Fluid fluid() {
            return fluid;
        }
    }

    private CbcGcCreateBasinSpill() {
    }
}