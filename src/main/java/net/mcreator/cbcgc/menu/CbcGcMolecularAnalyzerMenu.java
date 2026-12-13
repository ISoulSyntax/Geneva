package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.block.entity.CbcGcMolecularAnalyzerBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class CbcGcMolecularAnalyzerMenu extends AbstractContainerMenu implements CbcGcLabMenu {
    @Override public int[] slotPositions(){return new int[]{16,54,92,130,196};}
    private final CbcGcMolecularAnalyzerBlockEntity be;
    private final ContainerData data;
    public CbcGcMolecularAnalyzerMenu(int id,Inventory inventory,FriendlyByteBuf buf) {
        this(id,inventory,inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof CbcGcMolecularAnalyzerBlockEntity found?found:null);
    }
    public CbcGcMolecularAnalyzerMenu(int id,Inventory inventory,CbcGcMolecularAnalyzerBlockEntity be) {
        super(CbcGcModMenus.MOLECULAR_ANALYZER.get(),id);this.be=be;
        Container container=be==null || inventory.player.level().isClientSide?new SimpleContainer(5):be;
        data=be==null || inventory.player.level().isClientSide?new SimpleContainerData(4):be.data;
        int[] xs=slotPositions();
        for(int i=0;i<5;i++) {
            final int index=i;
            addSlot(new Slot(container,i,xs[i],SAMPLE_Y) {
                @Override public boolean mayPlace(ItemStack stack){return !working() && CbcGcMolecularAnalyzerBlockEntity.accepts(index,stack);}
                @Override public boolean mayPickup(Player player){return !working();}
                @Override public int getMaxStackSize(){return index==2 || index==3?64:1;}
            });
        }
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inventory,9+row*9+col,PLAYER_X+col*18,PLAYER_Y+row*18));
        for(int col=0;col<9;col++)addSlot(new Slot(inventory,col,PLAYER_X+col*18,HOTBAR_Y));
        addDataSlots(data);
    }
    public int data(int index){return data.get(index);}
    public boolean working(){return data.get(2)!=0;}
    @Override public boolean clickMenuButton(Player player,int id) {
        return id==0 && be!=null && !player.level().isClientSide && player.containerMenu==this && stillValid(player) && be.activate(player);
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
