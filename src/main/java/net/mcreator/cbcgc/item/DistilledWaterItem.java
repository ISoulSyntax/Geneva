package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;


public class DistilledWaterItem
extends BucketItem {
    public DistilledWaterItem() {
        super(CbcGcModFluids.DISTILLED_WATER.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1).rarity(Rarity.COMMON));
    }
}
