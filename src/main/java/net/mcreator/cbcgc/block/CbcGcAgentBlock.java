package net.mcreator.cbcgc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.util.RandomSource;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.mcreator.cbcgc.fluid.CbcGcInstantReactions;

import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Блок жидкости для боевого отравляющего вещества.
 *
 * <p>Отличается от обычных блоков-жидкостей мода включённым случайным тиком: вещество
 * окутывает место, где стоит, и отдаёт его в общий реестр {@link CbcGcCwaFluids}, откуда
 * расходятся и эффекты, и будущая механика утечки. Само отравление наносится не отсюда,
 * а с тика сущности — причины описаны в {@link CbcGcCwaFluids}.
 *
 * <h2>Лужу нельзя ни снести, ни замостить</h2>
 * <p>Разлитое вещество — это не блок, а разлив. Убрать его руками нельзя, заложить кирпичом
 * или люком тоже нельзя: лужа остаётся, пока её не сольют ведром. Иначе вещество, до которого
 * специально доставляли снарядом, снималось бы одним блоком, и вся работа с пушкой теряла бы
 * смысл. Псевдоэфедрин ведёт себя так же, только у него запрет был неполным — его всё равно
 * можно было выкопать киркой.
 *
 * <p>Три независимых запрета, потому что каждый закрывает свою дыру:
 * <ul>
 *   <li>{@code strength(-1.0F, 3600000.0F)} — ванильная величина «неразрушимый блок».
 *       {@code BlockBehaviour#getDestroyProgress} для неё всегда возвращает ноль, поэтому
 *       даже незеритовой киркой с эффективностью V лужа не копается. Второе число — сопротивление
 *       взрыву: {@code Explosion} тратит на блок силу {@code (resistance + 0.3) * 0.3}, и при
 *       таком сопротивлении луч гаснет, не дойдя до конца.</li>
 *   <li>{@link #canBeReplaced} — запрет на установку блока. Проверяется не флаг
 *       {@code replaceable} в свойствах, а переопределённый метод: иначе сломалось бы
 *       и течение самой жидкости (оно ходит по {@code Level#setBlock} и флаг не читает,
 *       но читают его {@code BucketItem} и ванильные правила заливки).</li>
 *   <li>{@code PushReaction.BLOCK} вместо {@code DESTROY} — поршень не сносит лужу
 *       и не утаскивает её на себе, а просто упирается и не двигается.</li>
 * </ul>
 */
public class CbcGcAgentBlock
extends LiquidBlock {

    /**
     * Ванильная величина «блок не копается». Отличается от прочих отрицательных значений
     * тем, что {@code BlockBehaviour#getDestroyProgress} сравнивает её именно с
     * {@code -1.0F} и при совпадении отдаёт ноль.
     */
    private static final float UNBREAKABLE = -1.0F;

    /** Сопротивление взрыву, как у бедрока. */
    private static final float EXPLOSION_RESISTANCE = 3600000.0F;

    private final String agentKey;

    public CbcGcAgentBlock(Supplier<? extends FlowingFluid> fluidSupplier, String agentKey) {
        this(fluidSupplier, agentKey, UnaryOperator.identity());
    }

    /**
     * Конструктор, позволяющий подклассификации дописать к свойствам блока своё.
     *
     * <p>Отдельная перегрузка нужна для одной вещи: свет от горящей лужи задаётся в свойствах
     * ({@code Properties#lightLevel}), а не переопределением метода у блока. Свет считает не
     * блок, а состояние — {@code BlockStateBase#initLightEmission} берёт величину из свойств
     * один раз при создании состояния и кэширует её, а движок света читает именно кэш
     * {@code state.getLightEmission()}. Поэтому переопределение {@code getLightEmission}
     * у блока не дало бы ничего, а добавление свойства после {@code super(...)} — тем более.
     */
    protected CbcGcAgentBlock(Supplier<? extends FlowingFluid> fluidSupplier, String agentKey,
                              UnaryOperator<BlockBehaviour.Properties> customise) {
        super((FlowingFluid) fluidSupplier.get(), customise.apply(agentProperties()));
        this.agentKey = agentKey;
    }

    /** Общие для всех веществ свойства блока-лужи. Точка подключения для {@link #CbcGcAgentBlock(Supplier, String, UnaryOperator)}. */
    private static BlockBehaviour.Properties agentProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WATER)
                .strength(UNBREAKABLE, EXPLOSION_RESISTANCE)
                .noCollission()
                .liquid()
                .replaceable()
                .randomTicks()
                // BLOCK, а не DESTROY: иначе поршень сносит лужу, как и любую воду
                .pushReaction(PushReaction.BLOCK)
                .sound(net.minecraft.world.level.block.SoundType.EMPTY)
                .noLootTable();
    }

    /** Ключ вещества, ради которого этот блок и существует. */
    public String agentKey() {
        return agentKey;
    }

    /**
     * Запрет замостить лужу: любое {@code BlockItem} (кирпич, люк, блок Create) проверяет
     * этот метод через {@code BlockPlaceContext#canPlace()} и отказывается ставиться.
     *
     * <p>Переопределяется именно перегрузка с {@link BlockPlaceContext}: одноимённая
     * перегрузка с {@code Fluid} отвечает за то, можно ли вылить ведро в этот блок, и
     * {@code BucketItem} ходит через неё — вернуть {@code false} и там было бы значит
     * запретить сбор вещества ведром, то есть ровно то, чего здесь добиваются.
     */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return false;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState,
                           boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        // Реестр источников заполняется при установке, а не сканированием мира каждый тик.
        if (level instanceof ServerLevel serverLevel && !oldState.is(state.getBlock())) {
            CbcGcGasField.registerSource(serverLevel, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                            boolean movedByPiston) {
        if (level instanceof ServerLevel serverLevel && !state.is(newState.getBlock())) {
            CbcGcGasField.unregisterSource(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);

        // Контакт с щёлочью или отбеливателем важнее декоративных пузырьков: если блок
        // превратился в продукт, нижняя часть тика ему уже не нужна.
        if (CbcGcInstantReactions.onRandomTick(level, pos, state)) {
            return;
        }

        // Само-починка реестра: блок мог прийти из старого мира или из команды, где onPlace
        // не вызывался; случайный тик всё равно рано или поздно зарегистрирует источник.
        CbcGcGasField.registerSource(level, pos);

        CbcGcCwaFluids.Agent agent = CbcGcCwaFluids.agent(agentKey);
        if (agent == null || random.nextInt(8) != 0) {
            return;
        }
        // отравляющее вещество заметно окутывает место, где оно стоит
        level.sendParticles(ParticleTypes.ENCHANTED_HIT,
                pos.getX() + 0.2 + random.nextDouble() * 0.6,
                pos.getY() + 1.0,
                pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                1, 0.0, 0.02, 0.0, 0.0);
        if (random.nextInt(24) == 0) {
            level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, 0.3f, 1.4f);
        }
    }
}
