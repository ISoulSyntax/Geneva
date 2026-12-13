package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.block.entity.CbcGcMedicalAnalyzerBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class CbcGcMedicalAnalyzerMenu extends AbstractContainerMenu implements CbcGcLabMenu {
    @Override public int[] slotPositions(){return new int[]{21,67,113,196};}
    private final CbcGcMedicalAnalyzerBlockEntity be;
    private final ContainerData data;
    public CbcGcMedicalAnalyzerMenu(int id,Inventory inventory,FriendlyByteBuf buf) {
        this(id,inventory,inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof CbcGcMedicalAnalyzerBlockEntity found?found:null);
    }
    public CbcGcMedicalAnalyzerMenu(int id,Inventory inventory,CbcGcMedicalAnalyzerBlockEntity be) {
        super(CbcGcModMenus.MEDICAL_ANALYZER.get(),id);this.be=be;
        Container container=be==null || inventory.player.level().isClientSide?new SimpleContainer(4):be;
        data=be==null || inventory.player.level().isClientSide?new SimpleContainerData(7):be.data;
        int[] xs=slotPositions();
        for(int i=0;i<4;i++) {
            final int index=i;
            addSlot(new Slot(container,i,xs[i],SAMPLE_Y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    if(working())return false;
                    return index==0?stack.is(CbcGcModItems.TEST_TUBE) && CbcGcSyringeItem.sample(stack)!=null
                            :index==1?CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null
                            :index==2 && CbcGcMedicalAnalyzerBlockEntity.blankPaper(stack);
                }
                @Override public boolean mayPickup(Player player){return !working();}
                @Override public int getMaxStackSize(){return index==0 || index==3?1:64;}
            });
        }
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inventory,9+row*9+col,PLAYER_X+col*18,PLAYER_Y+row*18));
        for(int col=0;col<9;col++)addSlot(new Slot(inventory,col,PLAYER_X+col*18,HOTBAR_Y));
        addDataSlots(data);
    }
    public int data(int index){return data.get(index);}
    public boolean working(){return data.get(2)!=0;}
    public boolean ready(){return data.get(4)!=0;}
    public boolean finished(){return data.get(5)!=0;}
    @Override public boolean clickMenuButton(Player player,int id) {
        return id==0 && be!=null && !player.level().isClientSide && player.containerMenu==this && stillValid(player) && be.activate(player);
    }
    @Override public boolean stillValid(Player player){return be!=null && be.stillValid(player);}
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(index<0 || index>=slots.size())return ItemStack.EMPTY;
        var slot=slots.get(index);if(!slot.hasItem() || !slot.mayPickup(player))return ItemStack.EMPTY;
        var stack=slot.getItem();var original=stack.copy();
        if(index<4){if(!moveItemStackTo(stack,4,slots.size(),true))return ItemStack.EMPTY;}
        else if(!moveItemStackTo(stack,0,3,false))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        return original;
    }
}
