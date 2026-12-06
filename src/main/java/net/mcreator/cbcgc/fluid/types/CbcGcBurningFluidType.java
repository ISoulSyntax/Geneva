package net.mcreator.cbcgc.fluid.types;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.mcreator.cbcgc.block.CbcGcReactiveAgentBlock;

/**
 * Тип жидкости вещества, у которого есть горячее состояние.
 *
 * <p>Единственное отличие от {@link CbcGcAgentFluidType} — второй комплект текстур, который
 * подставляется, когда под лужей горит блок. Всё остальное, включая плотность и звуки,
 * наследуется как есть: горящий напалм это тот же напалм, а не другая жидкость, и ведро
 * у него общий с холодным.
 *
 * <h2>Почему отдельный тип жидкости, а не отдельная жидкость</h2>
 * <p>Вариант «завести в моде вторую жидкость {@code burning_napalm}» дал бы настоящее
 * пламя и дым, но потребовал бы собственных блока, ведра, моделей, рецептов разлива и
 * перевода, а главное — перевёл бы вещество в другое: горящая лужа перестала бы быть
 * тем же отравляющим веществом, и вёдра, и эффекты, и описание в JEI разъехались бы.
 * Здесь вещество остаётся собой, а горение живёт в состоянии блока.
 *
 * <h2>Как выбирается текстура</h2>
 * <p>Отрисовкой жидкостей занимается {@code FluidRenderer}, а он берёт текстуры у типа
 * жидкости, а не у модели блока, и спрашивает их прямо по месту:
 * {@code IClientFluidTypeExtensions#getStillTexture(FluidState, BlockAndTintGetter, BlockPos)}.
 * Поэтому достаточно посмотреть на блок по этому же {@code BlockPos} — он и есть
 * источник лужи. Модель блока при этом не участвует вовсе: у блоков-жидкостей
 * {@code RenderShape#INVISIBLE}, рисует их движок жидкостей.
 *
 * <p>Проверка узкая и на два {@code instanceof}: сначала блок, потом его состояние.
 * Второе обязательно — {@code getValue} на чужом блоке бросил бы исключение, а первый
 * отсекает ещё и все тридцать шесть обычных блоков-жидкостей мода, для которых этот метод
 * зовётся на каждом кадре.
 */
public class CbcGcBurningFluidType
extends CbcGcAgentFluidType {

    private final ResourceLocation burningStillTexture;
    private final ResourceLocation burningFlowingTexture;

    /**
     * @param textureBaseName базовое имя текстур ({@code <name>_still}, {@code <name>_flow});
     *                        горящие берутся как {@code <name>_burning_still} и {@code <name>_burning_flow}
     * @param density        плотность в килограммах на кубический метр
     */
    public CbcGcBurningFluidType(String textureBaseName, int density) {
        super(textureBaseName, density);
        this.burningStillTexture = ResourceLocation.parse("cbc_gc:block/" + textureBaseName + "_burning_still");
        this.burningFlowingTexture = ResourceLocation.parse("cbc_gc:block/" + textureBaseName + "_burning_flow");
    }

    @Override
    protected ResourceLocation stillTextureAt(BlockAndTintGetter level, BlockPos pos) {
        return isBurning(level, pos) ? burningStillTexture : super.stillTextureAt(level, pos);
    }

    @Override
    protected ResourceLocation flowingTextureAt(BlockAndTintGetter level, BlockPos pos) {
        return isBurning(level, pos) ? burningFlowingTexture : super.flowingTextureAt(level, pos);
    }

    private static boolean isBurning(BlockAndTintGetter level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof CbcGcReactiveAgentBlock)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.hasProperty(CbcGcReactiveAgentBlock.BURNING) && state.getValue(CbcGcReactiveAgentBlock.BURNING);
    }
}
