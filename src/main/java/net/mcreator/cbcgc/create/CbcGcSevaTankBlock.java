package net.mcreator.cbcgc.create;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankBlock;
import net.mcreator.cbcgc.compat.CbcGcCuriosCompat;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

/**
 * Баллон S.E.V.A. как блок: копия баллона Create по механике и виду (незеритная
 * модель через наш blockstate), но со своим типом блок-сущности.
 *
 * <h2>Зарядка</h2>
 * <p>Наследуется у Create: блок накачивается от вращения (шестерня сверху), не
 * работает под водой и показывает уровень компаратором.
 *
 * <h2>Снятие с блока</h2>
 * <p>ПКМ пустой рукой (или любым предметом, кроме блока) снимает баллон прямо в
 * curios-слот спины — он же рабочий слот костюма. Нет curios или слот занят — баллон
 * уходит в инвентарь; нет и там места — блок остаётся на стене. У Create баллон
 * возвращается в слот нагрудника, наш по смыслу живёт на спине.
 *
 * <h2>Дроп при разрушении</h2>
 * <p>Как у Create: заряд воздуха теряется (баллон опустошается), пользовательское
 * имя из наковальни сохраняется.
 */
public class CbcGcSevaTankBlock extends BacktankBlock {

    private static final String CURIOS_MODID = "curios";

    public CbcGcSevaTankBlock(Properties properties) {
        super(properties);
    }

    // getBlockEntityClass() не переопределяется: у IBE<BacktankBlockEntity> возвращаемый
    // тип жёстко Class<BacktankBlockEntity>, а наш подкласс сущности всё равно является
    // BacktankBlockEntity — родительская реализация корректна.

    @Override
    public BlockEntityType<? extends CbcGcSevaTankBlockEntity> getBlockEntityType() {
        return CbcGcBlockEntities.SEVA_TANK.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (player == null || player instanceof FakePlayer) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player.isShiftKeyDown()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player.getMainHandItem().getItem() instanceof BlockItem) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            ItemStack tank = getCloneItemStack(level, pos, state);
            if (!storeSomewhere(player, tank)) {
                // Инвентарю некуда — блок остаётся стоять, попробуют ещё раз.
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.75F, 1);
            level.destroyBlock(pos, false);
        }
        return ItemInteractionResult.SUCCESS;
    }

    /** Слот спины, затем инвентарь. */
    private static boolean storeSomewhere(Player player, ItemStack tank) {
        if (ModList.get().isLoaded(CURIOS_MODID) && CbcGcCuriosCompat.putInBack(player, tank)) {
            return true;
        }
        return player.getInventory().add(tank);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);

        BlockEntity blockEntity = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (!(blockEntity instanceof CbcGcSevaTankBlockEntity tankEntity)) {
            return drops;
        }

        // Заряд при разрушении теряется — как у Create: снятый с опустошением баллон
        // снова требует прокачки. Имя с наковальни живёт в компонентном патче.
        DataComponentPatch components = tankEntity.getComponentPatch()
            .forget(component -> component.equals(AllDataComponents.BACKTANK_AIR));
        if (components.isEmpty()) {
            return drops;
        }

        return drops.stream()
            .peek(stack -> {
                if (stack.is(CbcGcModItems.SEVA_TANK.get())) {
                    stack.applyComponents(components);
                }
            })
            .toList();
    }
}
