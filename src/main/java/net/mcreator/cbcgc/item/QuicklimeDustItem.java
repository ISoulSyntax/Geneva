package net.mcreator.cbcgc.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public class QuicklimeDustItem
extends Item {
    public QuicklimeDustItem() {
        super(new Item.Properties().stacksTo(64).rarity(Rarity.COMMON));
    }
}
