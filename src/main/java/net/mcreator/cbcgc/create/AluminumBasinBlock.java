package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Чаша Create на 4 слота жидкости.
 *
 * <p>Свой {@link BlockEntityType} обязателен: у Create статический
 * {@code BasinBlockEntity.registerCapabilities} регистрирует Fluid/Item capability только для
 * {@code AllBlockEntityTypes.BASIN}, а миксер читает их через {@code level.getCapability} — без
 * регистрации наш тип рецептов не подошёл бы никогда.
 *
 * <p>{@code getBlockEntityClass()} переопределять не нужно: {@code IBE#newBlockEntity} создаёт
 * сущность через {@code getBlockEntityType().create(...)}.
 */
public class AluminumBasinBlock extends BasinBlock {

    public AluminumBasinBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends BasinBlockEntity> getBlockEntityType() {
        return CbcGcBlockEntities.ALUMINUM_BASIN.get();
    }
}
