package net.mcreator.cbcgc.fluid.types;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.mcreator.cbcgc.init.CbcGcChemicalFormulas;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * Общий тип жидкости мода: к обычному описанию жидкости дописывается её химическая формула.
 *
 * <p>Зачем это нужно. Формула на ведре добавляется через {@code ItemTooltipEvent}, потому что ведро —
 * обычный предмет. У самой жидкости предмета нет: в реестре она лежит как {@code Fluid}, и
 * {@code ItemTooltipEvent} про неё не срабатывает. В 1.21.1 у NeoForge вообще нет хука на
 * дополнительные строки тултипа жидкости (в {@link FluidStack} нет даже метода
 * {@code getTooltipLines}, а {@link FluidType} не реализует никакого расширения тултипа), поэтому
 * единственная точка, куда можно вписать текст, — это имя жидкости.
 *
 * <p>Имя жидкости — это первая строка тултипа у JEI (см. {@code FluidHelper.getTooltip}, который
 * берёт {@link FluidStack#getDisplayName()}), а внизу JEI дописывает объём. Поэтому в JEI, в чате и
 * где угодно ещё жидкость будет называться «Аммиак (NH₃)» — формула едет вместе с названием.
 *
 * <p>Ведущий блок жидкости берёт имя уже из этого метода, так что подпись видна и на блоке в мире.
 * При этом название <em>предмета</em> ведра не меняется: оно задаётся ключом
 * {@code item.cbc_gc.<вещество>_bucket} и выводится отдельно от названия жидкости.
 */
public class CbcGcFluidType extends FluidType {

    public CbcGcFluidType(Properties properties) {
        super(properties);
    }

    @Override
    public Component getDescription(FluidStack stack) {
        Component description = super.getDescription(stack);
        if (stack == null || stack.isEmpty()) {
            return description;
        }

        ResourceLocation key = BuiltInRegistries.FLUID.getKey(stack.getFluid());
        if (key == null) {
            return description;
        }

        String formula = CbcGcChemicalFormulas.resolveFluid(key.getPath());
        if (formula == null) {
            return description;
        }

        return description.copy()
            .append(Component.literal(" (" + formula + ")").withStyle(ChatFormatting.GRAY));
    }
}
