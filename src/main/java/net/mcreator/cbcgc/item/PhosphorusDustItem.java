package net.mcreator.cbcgc.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public class PhosphorusDustItem
extends Item {
    public PhosphorusDustItem() {
        super(new Item.Properties().stacksTo(64).rarity(Rarity.COMMON));
    }
}
