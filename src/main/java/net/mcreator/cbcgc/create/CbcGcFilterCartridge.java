package net.mcreator.cbcgc.create;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Wear travels with the single active item, including removal and reinsertion. */
public final class CbcGcFilterCartridge {
    public static final int USES=3;
    private static final String KEY="cbc_gc_filter_uses";
    private CbcGcFilterCartridge() {}
    public static int remaining(ItemStack stack) {
        if(stack.isEmpty())return 0;
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.contains(KEY)?Math.clamp(tag.getInt(KEY),0,USES):USES;
    }
    public static void use(ItemStack stack) {
        int remaining=remaining(stack)-1;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt(KEY,remaining));
    }
}
