package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Часть костюма S.E.V.A. — «Special Environmental Ventilation Armor» (рус. «Система
 * Единого Воздушного Аккумулирования»).
 *
 * <p>Отдельные части сами по себе не защищают: герметичный контур собирается только
 * полным сетом вместе с баллоном в curios-слоте спины, см.
 * {@link net.mcreator.cbcgc.gasmask.CbcGcSevaSuit}.
 *
 * <p>Шлем — исключение в одну сторону: в него встроен газоанализатор. Радиус хранится
 * тем же компонентом {@code analyzer_radius}, что и у переносного прибора, и
 * переключается Shift+ПКМ шлема в руке: 4 → 8 → 16 → 32 → 4. Сервер анализатора
 * учитывает шлем на голове, см. {@code CbcGcGasAnalyzerServer}.
 */
public class CbcGcSevaSuitItem extends ArmorItem {

    public CbcGcSevaSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Shift+ПКМ шлема в руке — переключение радиуса анализатора; без Shift —
        // обычное надевание брони.
        if (getType() == Type.HELMET && player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                int next = CbcGcGasAnalyzerItem.nextRadius(CbcGcGasAnalyzerItem.radiusOf(stack));
                stack.set(CbcGcModDataComponents.ANALYZER_RADIUS.get(), next);
                player.displayClientMessage(
                        Component.translatable("message.cbc_gc.seva_analyzer.radius", next), true);
                level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP,
                    SoundSource.PLAYERS, 0.5F, 1.4F);
            }
            return InteractionResultHolder.success(stack);
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.seva.set")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.seva.vapor")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.seva.contact")
                .withStyle(ChatFormatting.DARK_GRAY));
        if (getType() == Type.HELMET) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.seva.analyzer",
                    CbcGcGasAnalyzerItem.radiusOf(stack))
                    .withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.translatable("tooltip.cbc_gc.seva.cycle")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
