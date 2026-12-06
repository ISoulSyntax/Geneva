package net.mcreator.cbcgc.fluid.types;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.BlockAndTintGetter;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * Тип жидкости для боевых отравляющих веществ.
 *
 * <p>Отличается от прочих жидкостей мода только тем, что текстуры задаются при создании,
 * а не зашиты в отдельном классе. Иначе на каждое вещество пришлось бы заводить свой класс
 * ради двух строк с путями к текстурам.
 *
 * <p>{@code density} задаётся на вещество, потому что вещества разные по плотности. Газы,
 * которые в реальности тяжелее воздуха (хлор 3,2 кг/м³, фосген 4,7, хлорциан 2,9, CO 1,15),
 * получают отрицательную плотность — иначе разлитое вещество всплывало бы и не стояло
 * лужей на земле. А жидкости-агенты, наоборот, должны тонуть, иначе в них невозможно
 * стоять и невозможно получить отравление: серная кислота 1840 кг/м³, нитроглицерин 1600,
 * хлороформ 1470, напалм около 900. Поэтому плотность — параметр конструктора, а не константа.
 *
 * <h2>Почему жидкость-агент не гасит огонь</h2>
 * <p>{@code canExtinguish} стоит {@code false}, и это не мелочь: именно из-за него раньше
 * <em>вся</em> механика зажигания на сущности не работала. Проверка огня в
 * {@code LivingEntity#tick} вызывает {@code extinguishFire()} для любой жидкости, у которой
 * этот флаг включён, и делает это <b>каждый тик</b> — то есть горение гасилось прежде, чем
 * доходило до очереди. Зашёл в нитроглицерин с огнём на себе — огонь сняли, поджигать
 * больше нечем, и подрыва не происходит. Точно то же, что в жизни, делает вода, и ровно
 * поэтому флаг нельзя ставить всем подряд «на всякий случай».
 *
 * <p>Вода тушит, и это не потому что она жидкость, а потому что она отбирает тепло и
 * заливает кислород. Ни один из агентов мода не делает ни того, ни другого: хлор, фосген и
 * кристаллы блю тушат не лучше, а напалм, серная кислота и нитроглицерин — это горящие
 * жидкости класса B, и вода на них не тушит, а разносит. Пена тоже не выход: поверхностно-
 * активное вещество смачивает топливо, но не отбирает тепло, поэтому горение идёт дальше,
 * а не прекращается. В списке веществ мода и не должно быть ни одного, который тушит.
 *
 * <p>Настоящие огнетушители в моде остались на своём месте — это отдельные жидкости,
 * которые являются водой или водным раствором ({@code distilled_water}, {@code salt_water},
 * {@code brine}, {@code bleach}, {@code soap}, {@code urine}, {@code vinegar} и другие).
 * У них флаг включён, и агентами они не являются.
 */
public class CbcGcAgentFluidType
extends CbcGcFluidType {

    private final ResourceLocation stillTexture;
    private final ResourceLocation flowingTexture;

    /**
     * @param textureBaseName базовое имя текстур вещества ({@code <name>_still}, {@code <name>_flow})
     * @param density         плотность в кг/м³ со знаком минус для газов
     */
    public CbcGcAgentFluidType(String textureBaseName, int density) {
        super(FluidType.Properties.create()
            .fallDistanceModifier(0.0f)
            .canExtinguish(false)
            .supportsBoating(true)
            .canHydrate(true)
            .motionScale(0.007)
            .density(density)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH));
        this.stillTexture = ResourceLocation.parse("cbc_gc:block/" + textureBaseName + "_still");
        this.flowingTexture = ResourceLocation.parse("cbc_gc:block/" + textureBaseName + "_flow");
    }

    /**
     * Текстура стоячей жидкости в конкретном месте мира.
     *
     * <p>Вынесено в метод, а не оставлено константой в анонимном классе ради одного
     * подкласса {@link CbcGcBurningFluidType}, которому нужно подменить текстуру у
     * горящей лужи: анонимный класс видит только свои поля, и переопределить его поведение
     * извне нельзя. Метод принимает место, а не только состояние жидкости, потому что
     * «горит или нет» хранится именно в состоянии блока под лужей.
     */
    protected ResourceLocation stillTextureAt(BlockAndTintGetter level, BlockPos pos) {
        return stillTexture;
    }

    /** Текущий аналог {@link #stillTextureAt} для текучей жидкости. */
    protected ResourceLocation flowingTextureAt(BlockAndTintGetter level, BlockPos pos) {
        return flowingTexture;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return stillTexture;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return flowingTexture;
            }

            @Override
            public ResourceLocation getStillTexture(net.minecraft.world.level.material.FluidState state,
                                                     BlockAndTintGetter level, BlockPos pos) {
                return stillTextureAt(level, pos);
            }

            @Override
            public ResourceLocation getFlowingTexture(net.minecraft.world.level.material.FluidState state,
                                                       BlockAndTintGetter level, BlockPos pos) {
                return flowingTextureAt(level, pos);
            }
        });
    }
}
