package net.mcreator.cbcgc.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public class SaltItem
extends Item {
    public SaltItem() {
        super(new Item.Properties().stacksTo(64).rarity(Rarity.COMMON));
    }
}
