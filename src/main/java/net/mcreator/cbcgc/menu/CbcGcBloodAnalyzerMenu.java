package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.block.entity.CbcGcBloodAnalyzerBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class CbcGcBloodAnalyzerMenu extends AbstractContainerMenu implements CbcGcLabMenu {
    @Override public int[] slotPositions(){return new int[]{22,67,153,198};}
    private final CbcGcBloodAnalyzerBlockEntity be;
    private final Container container;
    private final ContainerData data;
    public CbcGcBloodAnalyzerMenu(int id,Inventory inventory,FriendlyByteBuf buf) {
        this(id,inventory,inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof CbcGcBloodAnalyzerBlockEntity found?found:null);
    }
    public CbcGcBloodAnalyzerMenu(int id,Inventory inventory,CbcGcBloodAnalyzerBlockEntity be) {
        super(CbcGcModMenus.BLOOD_ANALYZER.get(),id); this.be=be;
        container=inventoryForSide(be,inventory.player.level().isClientSide);
        data=be==null || inventory.player.level().isClientSide?new SimpleContainerData(CbcGcBloodAnalyzerBlockEntity.DATA_SIZE):be.data;
        int[] xs=slotPositions();
        for(int i=0;i<4;i++) {
            final int index=i;
            addSlot(new Slot(container,i,xs[i],SAMPLE_Y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return !working() && CbcGcBloodAnalyzerBlockEntity.validSlot(index,stack);
                }
                @Override public boolean mayPickup(Player player) { return !working(); }
                @Override public boolean isActive() {
                    return index!=CbcGcBloodAnalyzerBlockEntity.TUBE || hasItem()
                            || CbcGcModuleItem.data(container.getItem(CbcGcBloodAnalyzerBlockEntity.INPUT))==null;
                }
                @Override public int getMaxStackSize() { return index==1?64:1; }
            });
        }
        for(int row=0;row<3;row++) for(int col=0;col<9;col++) addSlot(new Slot(inventory,9+row*9+col,PLAYER_X+col*18,PLAYER_Y+row*18));
        for(int col=0;col<9;col++) addSlot(new Slot(inventory,col,PLAYER_X+col*18,HOTBAR_Y));
        addDataSlots(data);
    }
    /** Client slot packets must never pass through the machine's server-side operation locks. */
    public static Container inventoryForSide(CbcGcBloodAnalyzerBlockEntity be,boolean clientSide) {
        return be==null || clientSide ? new SimpleContainer(CbcGcBloodAnalyzerBlockEntity.SIZE) : be;
    }
    public boolean isFor(CbcGcBloodAnalyzerBlockEntity machine) { return be==machine; }
    public int data(int index) { return data.get(index); }
    public boolean working() { return data.get(2)!=0; }
    @Override public boolean clickMenuButton(Player player,int id) {
        if(be==null || player.isSpectator() || player.level().isClientSide || player.containerMenu!=this || !stillValid(player))return false;
        // A second viewer must not change an extraction click into an upgrade attempt.
        return id==(CbcGcModuleItem.data(be.getItem(0))==null?0:1) && be.start(player);
    }
    @Override public boolean stillValid(Player player) { return be!=null && be.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(working() || index<0 || index>=slots.size()) return ItemStack.EMPTY;
        var slot=slots.get(index);
        if(!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack=slot.getItem(); var original=stack.copy();
        if(index<4) { if(!moveItemStackTo(stack,4,slots.size(),true)) return ItemStack.EMPTY; }
        else if(!moveItemStackTo(stack,0,2,false)) return ItemStack.EMPTY;
        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }
}
