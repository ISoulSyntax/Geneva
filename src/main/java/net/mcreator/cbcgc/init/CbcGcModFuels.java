package net.mcreator.cbcgc.init;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;

@EventBusSubscriber
public class CbcGcModFuels {

    @SubscribeEvent
    public static void furnaceFuelBurnTimeEvent(FurnaceFuelBurnTimeEvent event) {
        ItemStack itemstack = event.getItemStack();
        Item item = itemstack.getItem();

        if (item == CbcGcModItems.HYDROGEN_BUCKET.get()) {
            event.setBurnTime(1000); // Укажите нужные значения времени горения (в тиках)
        } else if (item == CbcGcModItems.COMBUSTION_GEL_BUCKET.get()) {
            event.setBurnTime(32000);
        } else if (item == CbcGcModItems.METHANOL_BUCKET.get()) {
            event.setBurnTime(1600);
        } else if (item == CbcGcModItems.WOOD_ALCOHOL_BUCKET.get()) {
            event.setBurnTime(1000);
        } else if (item == CbcGcModItems.ACETONE_BUCKET.get()) {
            event.setBurnTime(1200);
        } else if (item == CbcGcModItems.HYDROGEN_PEROXIDE_BUCKET.get()) {
            event.setBurnTime(1000);
        }
        // Ацетонпероксида здесь нет намеренно. Пока он был просто органической жидкостью,
        // он стоял в этом списке вместе с ацетоном и перекисью, и правило «любая горючая
        // жидкость мода — топливо» было верным. Став веществом, он перестал быть
        // горючим: он детонирует от нагрева, а печь — это и есть нагрев.
        //
        // Событие касается только ванильных печей, коптилен и доменных печей; блендер
        // Create смотрит в свой FuelRegistry, и там ацетонпероксида не было никогда —
        // сжигать его нечем, нет ни одного рецепта blaze_burning. То есть от деления в
        // печи он не взрывается и не горит, а просто лежит: хранить его там безопасно.
        // Именно поэтому «ацетонпероксид два часа тлеет в топке» было не описанием
        // поведения вещества, а выдачей бесплатного топлива длиной в два часа.
    }
}