package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;

/**
 * Миксер, который мешает только рецепты {@link CbcGcRecipeTypes#ALUMINUM_MIXING}.
 *
 * <p>Отбор рецептов у Create целиком живёт в {@code matchStaticFilters}: базовый
 * {@code MechanicalMixerBlockEntity} пропускает рецепты с {@code r.getType() == create:mixing}
 * (и shapeless-крафт, если включён конфиг). Поиск при этом идёт по всем рецептам мира, а
 * {@code getRecipeCacheKey()} — просто ключ Guava-кэша, поэтому достаточно его заменить на свой
 * объект, чтобы не делить кэш с ванильным миксером.
 *
 * <p>Ни один класс Create не меняется и не патчится: обе точки расширения публичные и
 * переопределяются здесь.
 */
public class AluminumMixerBlockEntity extends MechanicalMixerBlockEntity {

    private static final Object ALUMINUM_MIXING_CACHE_KEY = new Object();

    /**
     * Замедление в 6 раз относительно ванильного миксера Create.
     *
     * <p>Делится именно {@link #getSpeed()}, а не {@code getTheoreticalSpeed()} и не поле
     * {@code speed}. Разница принципиальна:
     *
     * <ul>
     *   <li>{@code getTheoreticalSpeed()} читает {@code RotationPropagator} - так скорость
     *       расходится по сети, и её трогать нельзя, иначе замедлится вся contraption;</li>
     *   <li>{@code getTheoreticalSpeed()} же читает {@code addStressImpactStats} - по нему
     *       считается нагрузка в гуггл-статах, то есть блок продолжит показывать честный
     *       расход стресса на той же скорости сети.</li>
     * </ul>
     *
     * <p>Что замедляется через {@code getSpeed()}:
     *
     * <ul>
     *   <li>шестерёнка - {@code RotatingInstance.setup(be)} читает {@code be.getSpeed()};</li>
     *   <li>венчик - {@code getRenderedHeadRotationSpeed(pt)} тоже читает {@code getSpeed()};</li>
     *   <li>крафт - в {@code MechanicalMixerBlockEntity.tick()} длительность считается как
     *       {@code log2(512 / speed) * ceil(recipeSpeed * 15) + 1}.</li>
     * </ul>
     *
     * <p>Про крафт важно понимать честно: там логарифм, а не умножение, поэтому 6-кратное
     * падение скорости <em>само по себе</em> даёт не 6-кратное замедление крафта. Например при
     * recipeSpeed = 1 (множитель {@code ceil(1*15) = 15}) и сети 96 RPM:
     *
     * <pre>
     *   было:  log2((int)(512 / 96)) = log2(5)  = 2  -> 2*15+1 = 31 тик  (1.55 с)
     *   стало: log2((int)(512 / 16)) = log2(32) = 5  -> 5*15+1 = 76 тиков (3.80 с)
     * </pre>
     *
     * <p>То есть примерно в 2.4 раза медленнее, а не в 6. Это свойство формулы Create, а не
     * побочный эффект: ускорение всегда считается логарифмически, поэтому и штатный миксер на
     * вдвое большей скорости отрабатывает не вдвое быстрее.
     *
     * <p>Ровно в 6 раз крафт замедлен другим рычагом - полем {@code processing_time} в самих
     * рецептах, а не формулой длительности. Второй множитель в {@code processingTicks} равен
     * {@code ceil(processing_time * 0.15)}, поэтому {@code processing_time = 600} даёт ровно
     * {@code 90} вместо {@code 15}, то есть ровно ×6 к состоянию без этого поля. Поле
     * действительно применяется: {@code AluminumMixingRecipe} наследует {@code BasinRecipe}, а
     * тот - {@code StandardProcessingRecipe}, и {@code BasinRecipe.canSpecifyDuration()}
     * возвращает {@code true}, так что валидатор рецепт не отбрасывает. Таким образом
     * {@code tick()} трогать не пришлось.
     */
    public static final float SLOWDOWN_FACTOR = 6f;

    /**
     * Потребление стресса: {@code SU/t = 40 * RPM}.
     *
     * <p>Считается это в Create ровно так, как и задумано: {@code KineticNetwork} держит для
     * каждой кинетической сущности {@code calculateStressApplied()} и выдаёт итог как
     * {@code calculateStressApplied() * |getTheoreticalSpeed()|}, то есть
     * «базовый расход на 1 RPM, умноженный на RPM». Значит требуемой формуле
     * «40, умноженное на RPM» соответствует ровно одно число - базовый расход 40.
     *
     * <p>Для сравнения: у ванильного {@code create:mechanical_mixer} в {@code AllBlocks} стоит
     * {@code CStress.setImpact(4.0)}, то есть 4 SU на RPM. Здесь в десять раз дороже.
     *
     * <p>Значение берётся из {@code getTheoreticalSpeed()}, а не из {@link #getSpeed()}, поэтому
     * {@link #SLOWDOWN_FACTOR} на расход стресса не влияет: замедленный вал всё так же тянет
     * сеть на полной скорости и платит за неё полные 40 SU на RPM.
     *
     * <p>Почему переопределением, а не регистрацией в {@code BlockStressValues.IMPACTS}:
     * штатный для чужих мод способ - {@code CStress.setImpact(...)}, но он лежит в
     * {@code com.simibubi.create.infrastructure.config} и для не-Create блоков выбрасывает
     * {@code IllegalStateException} (проверка {@code assertFromCreate}). Прямая запись в
     * {@code IMPACTS} сработала бы так же, но {@code calculateStressApplied()} - ровно та точка,
     * из которой Create берёт и расход в сети, и подсказку в гогглях, так что одного
     * переопределения достаточно. Поле {@code lastStressApplied} заполняется вручную, чтобы
     * в точности повторить базовую реализацию: оно уезжает в contraption-NBT как
     * {@code AddedStress}.
     */
    public static final float STRESS_IMPACT_PER_RPM = 40f;

    public AluminumMixerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Конструктор для {@code BlockEntityType.Builder.of(...)}: тот принимает
     * {@code BlockEntitySupplier}, то есть {@code (BlockPos, BlockState)}. Тип сущности
     * достаётся из реестра - к моменту создания сущности он уже зарегистрирован.
     */
    public AluminumMixerBlockEntity(BlockPos pos, BlockState state) {
        this(CbcGcBlockEntities.ALUMINUM_MIXER.get(), pos, state);
    }

    /**
     * Скорость, на которой блок реально работает: скорость сети, делённая на
     * {@link #SLOWDOWN_FACTOR}.
     *
     * <p>Напрямую влияет на три вещи, и все три - ровно те, которые нужно замедлить:
     * шестерёнку ({@code RotatingInstance.setup}), венчик
     * ({@code getRenderedHeadRotationSpeed}) и длительность крафта (в {@code tick()} базового
     * миксера). На остальное не влияет: распространение по сети и расход стресса в гогглах
     * считаются через {@code getTheoreticalSpeed()}, который здесь не тронут.
     *
     * <p>Про крафт оговорка: в формуле Create второй множитель линейный, а первый
     * логарифмический, поэтому само по себе деление скорости на 6 даёт лишь примерно
     * ×1.4-1.9 к ванильному миксеру, а не ×6. Итоговые ×6 добираются отдельным рычагом -
     * полем {@code processing_time: 600} в рецептах, см. {@link #SLOWDOWN_FACTOR}.
     */
    @Override
    public float getSpeed() {
        return super.getSpeed() / SLOWDOWN_FACTOR;
    }

    /**
     * Базовый расход стресса на 1 RPM - то есть тот множитель, который Create умножает на
     * скорость сети. Подробности в {@link #STRESS_IMPACT_PER_RPM}.
     */
    @Override
    public float calculateStressApplied() {
        lastStressApplied = STRESS_IMPACT_PER_RPM;
        return lastStressApplied;
    }

    /**
     * Проверка минимальной скорости остаётся по реальной скорости сети, а не по замедленной.
     *
     * <p>Без этого миксер встал бы при слишком медленной contraption: {@code
     * MechanicalMixerBlock} требует {@code SpeedLevel.MEDIUM} (в конфиге по умолчанию 20 RPM),
     * и при {@link #SLOWDOWN_FACTOR} = 6 ванильный порог в 20 RPM превратился бы в 120 RPM от
     * сети. То есть блок объявлял бы «недостаточно быстро» и перестал бы работать в конфигурациях,
     * где обычный миксер Create работает штатно. Семантика требования - «хватает ли мощности
     * сети», а не «быстро ли крутится вал блока», так что здесь нужна настоящая скорость.
     *
     * <p>Заодно это сохраняет подсказку про недостаточную скорость и её цвет в гогглах: она
     * опирается на {@code isSpeedRequirementFulfilled()}, и без переопределения блок начал бы
     * ругаться «слишком медленно» на нормальных сборках.
     */
    @Override
    public boolean isSpeedRequirementFulfilled() {
        if (!(getBlockState().getBlock() instanceof IRotate rotate)) {
            return true;
        }
        return Math.abs(super.getSpeed()) >= rotate.getMinimumRequiredSpeedLevel().getSpeedValue();
    }

    @Override
    protected Object getRecipeCacheKey() {
        return ALUMINUM_MIXING_CACHE_KEY;
    }

    @Override
    protected boolean matchStaticFilters(RecipeHolder<? extends Recipe<?>> recipeHolder) {
        return recipeHolder.value().getType() == CbcGcRecipeTypes.ALUMINUM_MIXING;
    }

    /**
     * Вещество, из которого прямо сейчас идёт пар над миксером, или {@code null}, если
     * миксер не варит либо варит не то, что дымит.
     *
     * <p>Нужен для {@link net.mcreator.cbcgc.compat.CbcGcAgentVapor}: пар над миксером должен
     * знать результат рецепта, а не то, что сейчас налито в чашу - во время варки в чаше лежат
     * <i>ингредиенты</i>, и по ним пару не определить.
     *
     * <p>Всё нужное и так доступно наследнику, патчить Create не нужно: поле
     * {@code currentRecipe} и метод {@code isRunning()} у {@code BasinOperatingBlockEntity}
     * объявлены {@code protected}, а {@code getFluidResults()} у {@link ProcessingRecipe}
     * публичен. Поэтому весь доступ — это один метод в этом классе.
     *
     * <p>Берётся первый же отход-агент: рецепт с несколькими такими отходами - экзотика, а
     * разбирать, какой из них «главный», ради пара бессмысленно.
     */
    public CbcGcCwaFluids.Agent vaporAgent() {
        if (!isRunning() || !(currentRecipe instanceof ProcessingRecipe<?, ?> processing)) {
            return null;
        }
        for (FluidStack result : processing.getFluidResults()) {
            if (result.isEmpty()) {
                continue;
            }
            CbcGcCwaFluids.Agent agent = CbcGcCwaFluids.agent(CbcGcCwaFluids.agentKeyOf(result.getFluid()));
            if (agent != null) {
                return agent;
            }
        }
        return null;
    }
}
