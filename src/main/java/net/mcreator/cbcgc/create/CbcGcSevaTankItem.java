package net.mcreator.cbcgc.create;

import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.mcreator.cbcgc.gasmask.CbcGcBacktankAir;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * Баллон S.E.V.A.: предмет блока с полоской оставшегося воздуха.
 *
 * <p>Воздух хранится тем же компонентом Create ({@code BACKTANK_AIR}), что и у
 * медного баллона, поэтому зарядка блоком от вращения, полоска и предупреждения
 * «воздух кончается» достаются бесплатно.
 *
 * <p>Баллон носят в curios-слоте спины, и работает он только с нагрудником S.E.V.A.:
 * медный водолазный шлем к нему не подключается — см.
 * {@link net.mcreator.cbcgc.gasmask.CbcGcSevaSuit}.
 */
public class CbcGcSevaTankItem extends BlockItem {

    /** Цвет полоски воздуха — как у баллонов Create. */
    public static final int BAR_COLOR = 0xEFEFEF;

    public CbcGcSevaTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * Mth.clamp(
            BacktankUtil.getAir(stack) / (float) BacktankUtil.maxAir(stack), 0, 1));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        // Показываем время костюма, а не сырые единицы: полный баллон — 10 минут.
        int seconds = CbcGcBacktankAir.secondsForAir(BacktankUtil.getAir(stack),
                CbcGcBacktankAir.SEVA_MILLI_PER_TICK);
        tooltip.add(Component.translatable("tooltip.cbc_gc.seva_tank.air",
                StringUtil.formatTickDuration(seconds * 20, 20))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.seva_tank.slot")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.seva_tank.charge")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
