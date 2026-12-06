package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import java.util.ArrayList;
import java.util.List;

/** Lossless, lazy migration of legacy stacks; new and contaminated equipment share the same one-item limit. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcEquipmentStacks {
    public static boolean equipment(ItemStack stack) {
        return stack.is(CbcGcModItems.SYRINGE) || stack.is(CbcGcModItems.TEST_TUBE);
    }
    private static void split(ItemStack stack,List<ItemStack> surplus) {
        if(!equipment(stack))return;
        int count=stack.getCount();stack.set(DataComponents.MAX_STACK_SIZE,1);stack.setCount(1);
        for(int n=1;n<count;n++)surplus.add(stack.copyWithCount(1));
    }
    private static void give(Player player,ItemStack stack) {
        if(!player.getInventory().add(stack))player.drop(stack,false);
    }
    public static void normalizePlayer(Player player) {
        if(player.level().isClientSide)return;
        var surplus=new ArrayList<ItemStack>();
        for(int slot=0;slot<player.getInventory().getContainerSize();slot++)split(player.getInventory().getItem(slot),surplus);
        split(player.containerMenu.getCarried(),surplus);
        for(var item:surplus)give(player,item);
        if(!surplus.isEmpty())player.getInventory().setChanged();
    }
    public static void normalizeMenu(AbstractContainerMenu menu,Player player) {
        if(player.level().isClientSide)return;
        var surplus=new ArrayList<ItemStack>();
        for(var slot:menu.slots) {
            // Crafting output is a preview, not owned equipment. Locked paid operations must not be modified.
            if(slot instanceof ResultSlot || !slot.mayPickup(player))continue;
            var item=slot.getItem();if(!equipment(item))continue;
            split(item,surplus);slot.setChanged();
        }
        for(var item:surplus) {
            boolean placed=false;
            for(var slot:menu.slots)if(!(slot instanceof ResultSlot) && slot.isActive()
                    && slot.getItem().isEmpty() && slot.mayPlace(item)) {
                slot.setByPlayer(item);placed=true;break;
            }
            if(!placed)give(player,item);
        }
        normalizePlayer(player);
    }
    public static void normalizeDropped(ItemEntity entity) {
        if(entity.level().isClientSide || !equipment(entity.getItem()))return;
        var item=entity.getItem();int count=item.getCount();
        item.set(DataComponents.MAX_STACK_SIZE,1);item.setCount(1);entity.setItem(item);
        if(count<=1)return;
        // NBT preserves pickup delay, ownership, age and motion; each extra entity gets a fresh UUID.
        var saved=entity.saveWithoutId(new CompoundTag());saved.remove("UUID");
        for(int n=1;n<count;n++) {
            var extra=new ItemEntity(net.minecraft.world.entity.EntityType.ITEM,entity.level());extra.load(saved.copy());
            entity.level().addFreshEntity(extra);
        }
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        normalizePlayer(event.getEntity());
    }
    @SubscribeEvent public static void open(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open event) {
        normalizeMenu(event.getContainer(),event.getEntity());
    }
    @SubscribeEvent public static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if(event.getEntity() instanceof ItemEntity item)normalizeDropped(item);
    }
    private CbcGcEquipmentStacks() { }
}
