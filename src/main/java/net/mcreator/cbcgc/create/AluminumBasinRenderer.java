package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.basin.BasinRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Рендерер цинковой чаши.
 *
 * <p>Ничего не переопределяет. {@link BasinRenderer#renderFluids} полностью наследуется, и это
 * осознанное решение: свой вариант отрисовки жидкости здесь был лишним и давал три видимых бага
 * сразу - мгновенное появление жидкости вместо анимации, постоянно полную чашу независимо от
 * количества миллилитров и вертикальные «слои-бутерброды» вместо секторов.
 *
 * <p>Как считает сам Create (воспроизведено побайтово, чтобы не переписывать):
 *
 * <ul>
 *   <li>высота уровня - от <em>общего</em> количества жидкости: {@code clamp(total/2000, 0, 1)}
 *       и сглаживание {@code 1-(1-x)^2}, то есть 30 mB дают тонкий слой у дна, а не полную чашу;</li>
 *   <li>по горизонтали жидкость нарезается на <em>секторы</em>: граница {@code xMax} двигается по
 *       X на долю сегмента от суммарного объёма, поэтому четыре сегмента дают четыре полосы рядом
 *       по X, а не четыре яруса друг над другом;</li>
 *   <li>объём берётся через {@code segment.getTotalUnits(partialTick)} и
 *       {@code segment.getRenderedFluid()} - то есть из интерполируемых значений, за счёт чего
 *       уровень плавно поднимается при заливке, а не щёлкает.</li>
 * </ul>
 *
 * <p>Класс остаётся отдельным только ради явной регистрации на свой {@code BlockEntityType} и
 * чтобы зафиксировать в коде, что расхождений с Create здесь намеренно нет. Предметы, фильтры и
 * колбэки наследуются без изменений.
 */
public class AluminumBasinRenderer extends BasinRenderer {

    public AluminumBasinRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }
}
