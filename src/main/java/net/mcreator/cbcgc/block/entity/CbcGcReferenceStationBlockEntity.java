package net.mcreator.cbcgc.block.entity;

import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.create.CbcGcRearDrive;
import net.minecraft.core.particles.ParticleTypes;
import net.mcreator.cbcgc.diagnostic.CbcGcSafeReferences;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.mcreator.cbcgc.menu.CbcGcReferenceStationMenu;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;

/** Fixed cost and shaft work. No diagnostic status, candidate count, names or target in ContainerData. */
public final class CbcGcReferenceStationBlockEntity extends CbcGcLabBlockEntity {
    public static final int SAMPLE=0,KIT=1,VESSEL=2,OUTPUT=3,SIZE=4,WORK_TICKS=1200;
    private final NonNullList<ItemStack> items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
    private ItemStack pending=ItemStack.EMPTY;
    private int progress;
    public final ContainerData data=new ContainerData() {
        public int get(int i){return i==0?progress:i==1?WORK_TICKS:i==2?(working()?1:0):i==3?driveSignal():0;}
        public void set(int i,int value){if(i==0)progress=value;}
        public int getCount(){return 4;}
    };
    public CbcGcReferenceStationBlockEntity(BlockPos pos,BlockState state) {
        super(CbcGcBlockEntities.REFERENCE_STATION.get(),pos,state,SIZE,CbcGcLabDrive.REFERENCE);
    }
    @Override protected void clientTick() {
        if(!running() || level.getGameTime()%4!=0)return;
        // Wick centre (7,15,17) on the station's 32-texel grid, in the same frame as the rear shaft.
        var rear=CbcGcRearDrive.side(getBlockState());
        var left=rear.getClockWise();
        level.addParticle(ParticleTypes.SMALL_FLAME,
                worldPosition.getX()+.5+(9*left.getStepX()+rear.getStepX())/32d,
                worldPosition.getY()+.51,
                worldPosition.getZ()+.5+(9*left.getStepZ()+rear.getStepZ())/32d,0,.001,0);
    }
    public boolean working(){return !pending.isEmpty();}
    public static boolean accepts(int slot,ItemStack stack) {
        return slot==SAMPLE?stack.is(CbcGcModItems.TEST_TUBE) && CbcGcTubePathogens.blood(stack)!=null
                :slot==KIT?CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null
                :slot==VESSEL && stack.is(CbcGcModItems.TEST_TUBE) && !CbcGcTubePathogens.filled(stack)
                    && CbcGcTubePathogens.residue(stack).isEmpty()
                    && !stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
    }
    public boolean activate(Player player) {
        if(!(level instanceof ServerLevel server) || !stillValid(player) || player.isSpectator() || working())return false;
        if(!items.get(OUTPUT).isEmpty())return reject(player,"output");
        if(!accepts(KIT,items.get(KIT)))return reject(player,"kit");
        if(!accepts(VESSEL,items.get(VESSEL)))return reject(player,"tube");
        var result=CbcGcSafeReferences.get(server).prepare(server,items.get(SAMPLE));
        if(result.isEmpty())return reject(player,"sample");
        pending=result;progress=0;beginWork();
        items.get(KIT).shrink(1);items.get(VESSEL).shrink(1);setChanged();
        if(getSpeed()==0)player.displayClientMessage(Component.translatable("reference.cbc_gc.paused"),false);
        return true;
    }
    private boolean reject(Player player,String reason) {
        player.displayClientMessage(Component.translatable("reference.cbc_gc.missing_"+reason),false);return false;
    }
    @Override public void serverTick() {
        if(level==null || level.isClientSide || !working() || !powered())return;
        progress=advance(progress,WORK_TICKS);
        if(progress>=WORK_TICKS && items.get(OUTPUT).isEmpty()) {
            items.set(OUTPUT,pending);pending=ItemStack.EMPTY;
        }
        setChanged();
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.write(tag,provider,packet);if(packet)return;
        ContainerHelper.saveAllItems(tag,items,provider);
        tag.putInt("ReferenceProgress",progress);
        if(!pending.isEmpty())tag.put("ReferencePending",pending.save(provider));
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.read(tag,provider,packet);if(packet)return;
        items.clear();ContainerHelper.loadAllItems(tag,items,provider);
        progress=Math.max(0,Math.min(WORK_TICKS,tag.getInt("ReferenceProgress")));
        pending=ItemStack.parseOptional(provider,tag.getCompound("ReferencePending"));
        if(!pending.is(CbcGcModItems.SAFE_REFERENCE))pending=ItemStack.EMPTY;
    }
    @Override public int getContainerSize(){return SIZE;}
    @Override public boolean isEmpty(){return items.stream().allMatch(ItemStack::isEmpty);}
    @Override public ItemStack getItem(int slot){return slot>=0 && slot<SIZE?items.get(slot):ItemStack.EMPTY;}
    @Override public boolean canPlaceItem(int slot,ItemStack stack){return !working() && accepts(slot,stack);}
    @Override public ItemStack removeItem(int slot,int amount) {
        if(working() || slot<0 || slot>=SIZE)return ItemStack.EMPTY;
        var out=ContainerHelper.removeItem(items,slot,amount);setChanged();return out;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        return working() || slot<0 || slot>=SIZE?ItemStack.EMPTY:ContainerHelper.takeItem(items,slot);
    }
    @Override public void setItem(int slot,ItemStack stack) {
        if(working() || slot<0 || slot>=SIZE || slot!=OUTPUT && !stack.isEmpty() && !accepts(slot,stack))return;
        items.set(slot,stack);stack.limitSize(slot==KIT?64:1);setChanged();
    }
    @Override public void clearContent(){if(!working()){items.clear();setChanged();}}
    @Override public boolean stillValid(Player player){return Container.stillValidBlockEntity(this,player);}
    @Override public Component getDisplayName(){return Component.translatable("block.cbc_gc.reference_station");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new CbcGcReferenceStationMenu(id,inventory,this);}
}
