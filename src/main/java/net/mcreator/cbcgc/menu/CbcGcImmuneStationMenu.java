package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.block.entity.CbcGcImmuneStationBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.mcreator.cbcgc.network.CbcGcFormulaPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class CbcGcImmuneStationMenu extends AbstractContainerMenu {
    private final CbcGcImmuneStationBlockEntity be;
    private final ContainerData data;
    public CbcGcImmuneStationMenu(int id,Inventory inv,FriendlyByteBuf buf) {
        this(id,inv,inv.player.level().getBlockEntity(buf.readBlockPos()) instanceof CbcGcImmuneStationBlockEntity found?found:null);
    }
    public CbcGcImmuneStationMenu(int id,Inventory inv,CbcGcImmuneStationBlockEntity be) {
        super(CbcGcModMenus.IMMUNE_STATION.get(),id);this.be=be;
        boolean local=be==null || inv.player.level().isClientSide;
        Container container=local?new SimpleContainer(5):be;
        data=local?new SimpleContainerData(3):be.data;
        for(int i=0;i<5;i++) {
            final int index=i;
            addSlot(new Slot(container,i,i==4?259:128+30*i,78) {
                @Override public boolean mayPlace(ItemStack stack){return !working() && CbcGcImmuneStationBlockEntity.accepts(index,stack);}
                @Override public boolean mayPickup(Player player){return !working();}
                @Override public int getMaxStackSize(){return index==0 || index==4?1:64;}
            });
        }
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inv,9+row*9+col,65+col*18,153+row*18));
        for(int col=0;col<9;col++)addSlot(new Slot(inv,col,65+col*18,211));
        addDataSlots(data);
    }
    public int progress(){return data.get(0);}
    public int total(){return data.get(1);}
    public boolean working(){return total()>0;}
    public int driveSignal(){return data.get(2);}
    public boolean powered(){return driveSignal()>0;}
    public boolean start(Player player,CbcGcFormulaPayload order) {
        return containerId==order.menu() && player.containerMenu==this && stillValid(player)
                && be.start(player,order.target(),order.mask());
    }
    @Override public boolean stillValid(Player player){return be!=null && be.stillValid(player);}
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(index<0 || index>=slots.size())return ItemStack.EMPTY;
        var slot=slots.get(index);if(!slot.hasItem() || !slot.mayPickup(player))return ItemStack.EMPTY;
        var stack=slot.getItem();var original=stack.copy();
        if(index<5){if(!moveItemStackTo(stack,5,slots.size(),true))return ItemStack.EMPTY;}
        else if(!moveItemStackTo(stack,0,4,false))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        return original;
    }
}
