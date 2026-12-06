package net.mcreator.cbcgc.create;

import com.simibubi.create.content.equipment.armor.BacktankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Блок-сущность баллона S.E.V.A.
 *
 * <p>Зарядка, таймер и компоненты наследуются у Create целиком: блок точно так же
 * накачивается воздухом от вращения, не работает под водой и копит столько же.
 * Переопределяется только имя — родительский {@code getDefaultName} жёстко возвращает
 * описание медного баллона Create.
 *
 * <p>Пользовательское имя с наковальни хранится собственным полем и в NBT под тем же
 * ключом {@code CustomName}, что и у родителя: своё поле нужно потому, что родительское
 * приватное и читается только его {@code getName()}, который мы как раз подменяем.
 */
public class CbcGcSevaTankBlockEntity extends BacktankBlockEntity {

    private static final String CUSTOM_NAME_TAG = "CustomName";

    private Component customName;

    public CbcGcSevaTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public Component getName() {
        return customName != null ? customName
            : Component.translatable("block.cbc_gc.seva_tank");
    }

    @Override
    public void setCustomName(Component customName) {
        this.customName = customName;
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (customName != null) {
            compound.putString(CUSTOM_NAME_TAG, Component.Serializer.toJson(customName, registries));
        }
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        if (compound.contains(CUSTOM_NAME_TAG, 8)) {
            customName = Component.Serializer.fromJson(compound.getString(CUSTOM_NAME_TAG), registries);
        }
    }
}
