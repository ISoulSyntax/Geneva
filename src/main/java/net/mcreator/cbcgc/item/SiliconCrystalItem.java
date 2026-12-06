package net.mcreator.cbcgc.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public class SiliconCrystalItem
extends Item {
    public SiliconCrystalItem() {
        super(new Item.Properties().stacksTo(64).rarity(Rarity.COMMON));
    }
}
