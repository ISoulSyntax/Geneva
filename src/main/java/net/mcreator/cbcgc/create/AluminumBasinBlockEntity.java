package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.CombinedTankWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/**
 * Чаша с 4 слотами жидкости вместо двух.
 *
 * <p>Работает как обычная чаша Create (Belts, Filtering, рендер жидкости, нагрев от Blaze Burner),
 * но танки создаются на четыре сегмента по 1000 mB — всего 4000 mB на вход и на выход.
 *
 * <p>Сегменты важны именно для рендера: {@code BasinRenderer.renderFluids} обходит все сегменты
 * обоих танков и нарезает внутреннюю полость чаши по X на секторы пропорционально объёму
 * сегмента, так что четыре сегмента дают четыре полосы рядом, а не четыре яруса друг над другом.
 * Свою отрисовку переопределять не нужно и не следует - она ломала и уровень, и анимацию
 * (см. {@link AluminumBasinRenderer}).
 *
 * <p>Танки подменяются в {@link #addBehaviours(List)} — родитель вызывает этот хук из своего
 * конструктора и уже <em>после</em> него собирает {@code tanks} и {@code fluidCapability} из полей,
 * поэтому к моменту конца конструктора поля указывают на наши четырёхсегментные танки.
 */
public class AluminumBasinBlockEntity extends BasinBlockEntity {

    public static final int SEGMENTS = 4;
    public static final int SEGMENT_CAPACITY = 1000;
    public static final int TOTAL_CAPACITY = SEGMENTS * SEGMENT_CAPACITY;

    public AluminumBasinBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Конструктор для {@code BlockEntityType.Builder.of(...)}: тот принимает
     * {@code BlockEntitySupplier}, то есть {@code (BlockPos, BlockState)}. Тип сущности
     * достаётся из реестра - к моменту создания сущности он уже зарегистрирован.
     */
    public AluminumBasinBlockEntity(BlockPos pos, BlockState state) {
        this(CbcGcBlockEntities.ALUMINUM_BASIN.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);

        // Убираем два сегментных танка, созданных родителем, и кладём вместо них четырёхсегментные.
        behaviours.removeIf(b -> b instanceof SmartFluidTankBehaviour);

        inputTank = new SmartFluidTankBehaviour(SmartFluidTankBehaviour.INPUT, this, SEGMENTS, SEGMENT_CAPACITY, true)
                .whenFluidUpdates(this::notifyChangeOfContents);
        outputTank = new SmartFluidTankBehaviour(SmartFluidTankBehaviour.OUTPUT, this, SEGMENTS, SEGMENT_CAPACITY, true)
                .whenFluidUpdates(this::notifyChangeOfContents)
                .forbidInsertion();

        behaviours.add(inputTank);
        behaviours.add(outputTank);

        // Родитель собрал capability из старых танков, пересобираем.
        fluidCapability = new CombinedTankWrapper(outputTank.getCapability(), inputTank.getCapability());
    }

    /** Доступ наружу: {@code fluidCapability} у родителя protected. */
    public IFluidHandler getBasinFluidCapability() {
        return fluidCapability;
    }

    /** Доступ наружу: {@code itemCapability} у родителя protected. */
    public IItemHandlerModifiable getBasinItemCapability() {
        return itemCapability;
    }
}
