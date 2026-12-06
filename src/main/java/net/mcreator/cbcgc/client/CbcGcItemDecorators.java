package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.gasmask.CbcGcInstalledFilter;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Полоска ресурса фильтра поверх противогаза.
 *
 * <h2>Почему не через прочность предмета</h2>
 * <p>Самый простой путь — повесить на маску {@code MAX_DAMAGE} и {@code DAMAGE} и дать
 * ванильной полоске рисоваться сама собой. Так делать нельзя: маска стала бы
 * <em>ломаемым</em> предметом. Её чинил бы Mending, ей можно было бы восстановить ресурс
 * фильтра на наковальне, а при нуле она бы исчезла — то есть сломалась бы не только
 * фильтр, но и противогаз. Поэтому маска остаётся обычным неломаемым предметом, а полоска
 * рисуется отдельным декоратором NeoForge.
 *
 * <p>Декоратор регистрируется только на сам предмет маски CBC, а не на все предметы:
 * {@code ItemDecoratorHandler} при наличии декоратора сохраняет и сбрасывает состояние
 * OpenGL на каждой отрисовке, и вешать это на весь инвентарь незачем.
 */
public final class CbcGcItemDecorators {

    private static final ResourceLocation CBC_GAS_MASK =
        ResourceLocation.fromNamespaceAndPath("createbigcannons", "gas_mask");

    /** Те же координаты и толщина, что у ванильной полоски прочности. */
    private static final IItemDecorator FILTER_BAR = (graphics, font, stack, x, y) -> {
        CbcGcInstalledFilter installed = stack.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        if (installed == null || installed.filter().isEmpty()) {
            return false;
        }

        int total = Math.max(1, installed.filter().getMaxDamage());
        float ratio = Mth.clamp((float) installed.remainingTicks() / (float) total, 0.0F, 1.0F);
        int width = Math.round(13.0F * ratio);
        int color = Mth.hsvToRgb(ratio / 3.0F, 1.0F, 1.0F);

        // Ровно как ванильная полоска: двухпиксельный чёрный фон и однопиксельная заливка.
        graphics.fill(RenderType.guiOverlay(), x + 2, y + 13, x + 15, y + 15, 0xFF000000);
        if (width > 0) {
            graphics.fill(RenderType.guiOverlay(), x + 2, y + 13, x + 2 + width, y + 14,
                color | 0xFF000000);
        }
        return true;
    };

    public static void register(RegisterItemDecorationsEvent event) {
        Item mask = BuiltInRegistries.ITEM.get(CBC_GAS_MASK);
        if (mask != Items.AIR) {
            event.register(mask, FILTER_BAR);
        }
    }

    private CbcGcItemDecorators() {
    }
}
