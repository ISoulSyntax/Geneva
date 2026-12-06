package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;


public class NeutralizedAcidItem
extends BucketItem {
    public NeutralizedAcidItem() {
        super(CbcGcModFluids.NEUTRALIZED_ACID.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1).rarity(Rarity.COMMON));
    }
}
