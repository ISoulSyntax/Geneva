package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Газоанализатор.
 *
 * <p>Предмет пассивный: пока он лежит в инвентаре, сервер присылает клиенту список
 * обнаруженных рядом веществ, а клиент рисует плашку в левом верхнем углу и пищит при
 * новом обнаружении.
 *
 * <p>Радиус хранится на самом стеке компонентом {@code analyzer_radius}. ПКМ в руке
 * переключает 4 → 8 → 16 → 32 → 4 блока.
 */
public class CbcGcGasAnalyzerItem extends Item {

    /** Доступные радиусы. */
    public static final int[] RADII = {4, 8, 16, 32};

    public static final int DEFAULT_RADIUS = 32;

    public CbcGcGasAnalyzerItem(Properties properties) {
        super(properties);
    }

    public static int radiusOf(ItemStack stack) {
        int radius = stack.getOrDefault(CbcGcModDataComponents.ANALYZER_RADIUS.get(),
                DEFAULT_RADIUS);
        for (int allowed : RADII) {
            if (radius == allowed) {
                return radius;
            }
        }
        return DEFAULT_RADIUS;
    }

    /** Следующий радиус по кругу; чистая функция, проверяется JUnit-тестом. */
    public static int nextRadius(int current) {
        for (int i = 0; i < RADII.length; i++) {
            if (RADII[i] == current) {
                return RADII[(i + 1) % RADII.length];
            }
        }
        return RADII[0];
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }

        int next = nextRadius(radiusOf(stack));
        stack.set(CbcGcModDataComponents.ANALYZER_RADIUS.get(), next);
        player.displayClientMessage(
                Component.translatable("message.cbc_gc.gas_analyzer.radius", next), true);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP,
                SoundSource.PLAYERS, 0.5F, 1.4F);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.gas_analyzer", radiusOf(stack))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.gas_analyzer.passive")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.gas_analyzer.cycle")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
