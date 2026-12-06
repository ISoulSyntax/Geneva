package net.mcreator.cbcgc.client;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Client-side view of an existing slot at different GUI coordinates.
 * The underlying slot continues to own the container and its placement rules.
 */
public final class CbcGcRelocatedSlot extends Slot {
    private final Slot original;

    public CbcGcRelocatedSlot(Slot original, int x, int y) {
        super(original.container, original.getContainerSlot(), x, y);
        this.original = original instanceof CbcGcRelocatedSlot relocated ? relocated.original : original;
        this.index = original.index;
    }

    @Override public boolean mayPlace(ItemStack stack) { return original.mayPlace(stack); }
    @Override public boolean mayPickup(Player player) { return original.mayPickup(player); }
    @Override public boolean isActive() { return original.isActive(); }
    @Override public boolean isHighlightable() { return original.isHighlightable(); }
    @Override public boolean isFake() { return original.isFake(); }
    @Override public int getMaxStackSize() { return original.getMaxStackSize(); }
    @Override public int getMaxStackSize(ItemStack stack) { return original.getMaxStackSize(stack); }
    @Override public ItemStack getItem() { return original.getItem(); }
    @Override public void set(ItemStack stack) { original.set(stack); }
    @Override public void setByPlayer(ItemStack stack, ItemStack oldStack) { original.setByPlayer(stack, oldStack); }
    @Override public void setChanged() { original.setChanged(); }
    @Override public ItemStack remove(int amount) { return original.remove(amount); }
    @Override public void onTake(Player player, ItemStack stack) { original.onTake(player, stack); }
    @Override public void onQuickCraft(ItemStack oldStack, ItemStack newStack) { original.onQuickCraft(oldStack, newStack); }
    @Override public com.mojang.datafixers.util.Pair<net.minecraft.resources.ResourceLocation,
            net.minecraft.resources.ResourceLocation> getNoItemIcon() { return original.getNoItemIcon(); }
}
