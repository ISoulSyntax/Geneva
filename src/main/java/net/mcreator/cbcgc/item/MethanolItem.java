package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;


public class MethanolItem
extends BucketItem {
    public MethanolItem() {
        super(CbcGcModFluids.METHANOL.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1).rarity(Rarity.COMMON));
    }
}
