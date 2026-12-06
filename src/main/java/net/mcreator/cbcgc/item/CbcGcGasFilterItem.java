package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.gasmask.CbcGcFilterGroup;
import net.mcreator.cbcgc.gasmask.CbcGcGasMaskFilters;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Сменный фильтр противогаза.
 *
 * <p>ПКМ при надетой маске вставляет фильтр внутрь неё. Повторная вставка другого фильтра
 * возвращает старый в инвентарь, поэтому отдельная «вытащить» не нужна.
 *
 * <p>Прочность — не «сколько раз спас», а время: 3600 тиков (три минуты) носки. Полоска
 * прочности на предмете и есть остаток этого времени.
 */
public class CbcGcGasFilterItem extends Item {

    private final CbcGcFilterGroup group;

    public CbcGcGasFilterItem(Properties properties, CbcGcFilterGroup group) {
        super(properties);
        this.group = group;
    }

    public CbcGcFilterGroup group() {
        return group;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }

        String error = CbcGcGasMaskFilters.install(player, stack);
        if (error != null) {
            player.displayClientMessage(Component.translatable(error), true);
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.filter.protects", group.displayName())
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.filter.lifetime",
                CbcGcGasMaskFilters.FILTER_LIFETIME_TICKS / 20)
            .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.filter.install")
            .withStyle(ChatFormatting.DARK_GRAY));
    }
}
