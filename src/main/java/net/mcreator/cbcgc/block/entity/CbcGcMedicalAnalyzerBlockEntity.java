package net.mcreator.cbcgc.block.entity;

import net.mcreator.cbcgc.bio.CbcGcImmuneData;
import net.mcreator.cbcgc.bio.CbcGcMedicalReport;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.mcreator.cbcgc.menu.CbcGcMedicalAnalyzerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import java.util.UUID;

/** Paid work and a frozen result; the blood tube is not consumed. */
public final class CbcGcMedicalAnalyzerBlockEntity extends CbcGcLabBlockEntity {
    public static final int SAMPLE=0, KIT=1, PAPER=2, OUTPUT=3, SIZE=4;
    private final NonNullList<ItemStack> items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
    private UUID paidSnapshot;
    private ItemStack pending=ItemStack.EMPTY;
    private boolean printed;
    private int progress,total;
    public final ContainerData data=new ContainerData() {
        public int get(int i) { return switch(i) { case 0->progress; case 1->working()?total:CbcGcBioConfig.analysisTicks(); case 2->working()?1:0; case 3->CbcGcBioConfig.analysisCost(); case 4->ready() && !printed?1:0; case 5->ready() && printed?1:0; case 6->driveSignal(); default->0; }; }
        public void set(int i,int value) { if(i==0)progress=value; else if(i==1)total=value; }
        public int getCount(){return 7;}
    };
    public CbcGcMedicalAnalyzerBlockEntity(BlockPos pos,BlockState state) { super(CbcGcBlockEntities.MEDICAL_ANALYZER.get(),pos,state,SIZE,CbcGcLabDrive.MEDICAL); }
    public boolean working(){return paidSnapshot!=null && progress<total;}
    public boolean ready(){return paidSnapshot!=null && total>0 && progress>=total;}

    public boolean activate(Player player) {
        if(!(level instanceof ServerLevel server) || !stillValid(player) || working()) return false;
        var input=items.get(SAMPLE);
        var sample=CbcGcSyringeItem.sample(input);
        if(!input.is(CbcGcModItems.TEST_TUBE) || input.getCount()!=1 || sample==null
                || !sample.donorType().equals(ResourceLocation.withDefaultNamespace("player"))
                || sample.snapshotId().isEmpty()) return reject(player,"sample");
        var analysis=CbcGcImmuneData.get(server).analyze(sample);
        if(analysis.isEmpty()) return reject(player,"sample");
        if(ready() && sample.snapshotId().get().equals(paidSnapshot)) {
            // An operation already paid before the paper update can still be claimed.
            if(printed || !items.get(OUTPUT).isEmpty())return false;
            if(!blankPaper(items.get(PAPER)))return reject(player,"paper");
            items.get(PAPER).shrink(1);
            items.set(OUTPUT,CbcGcMedicalReport.create(sample,analysis.get()));
            printed=true;setChanged();return true;
        }
        var kit=items.get(KIT);
        int cost=CbcGcBioConfig.analysisCost();
        if(CbcGcBioKitItem.kit(kit,CbcGcBioKitItem.Kind.NUCLEOTIDE)==null || kit.getCount()<cost) return reject(player,"kit");
        if(!blankPaper(items.get(PAPER)))return reject(player,"paper");
        if(!items.get(OUTPUT).isEmpty())return reject(player,"output");
        paidSnapshot=sample.snapshotId().get();progress=0;beginWork();total=CbcGcBioConfig.analysisTicks();
        pending=CbcGcMedicalReport.create(sample,analysis.get());printed=false;
        kit.shrink(cost);items.get(PAPER).shrink(1);setChanged();return true;
    }
    public static boolean blankPaper(ItemStack stack) {
        return net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.blankPaper(stack);
    }
    private boolean reject(Player player,String reason) {
        player.displayClientMessage(Component.translatable("message.cbc_gc.medical_analyzer."+reason),true);return false;
    }
    @Override public void serverTick() {
        if(level==null || level.isClientSide || !working() || !powered())return;
        progress=advance(progress,total);
        if(progress>=total && !pending.isEmpty() && items.get(OUTPUT).isEmpty()) {
            items.set(OUTPUT,pending);pending=ItemStack.EMPTY;printed=true;
        }
        setChanged();
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.write(tag,registries,packet);if(packet)return;
        ContainerHelper.saveAllItems(tag,items,registries);
        if(paidSnapshot!=null)tag.putUUID("PaidSnapshot",paidSnapshot);
        if(!pending.isEmpty())tag.put("MedicalPendingReport",pending.save(registries));
        tag.putBoolean("MedicalPrinted",printed);
        tag.putInt("MedicalProgress",progress);tag.putInt("MedicalTotal",total);
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.read(tag,registries,packet);if(packet)return;
        items.clear();ContainerHelper.loadAllItems(tag,items,registries);
        paidSnapshot=tag.hasUUID("PaidSnapshot")?tag.getUUID("PaidSnapshot"):null;
        pending=ItemStack.parseOptional(registries,tag.getCompound("MedicalPendingReport"));
        if(!pending.isEmpty() && !pending.is(Items.PAPER))pending=ItemStack.EMPTY;
        printed=tag.getBoolean("MedicalPrinted");
        total=Math.max(0,Math.min(30000,tag.getInt("MedicalTotal")));
        progress=Math.max(0,Math.min(total,tag.getInt("MedicalProgress")));
        var sample=CbcGcSyringeItem.sample(items.get(SAMPLE));
        if(total==0 || sample==null || sample.snapshotId().isEmpty() || !sample.snapshotId().get().equals(paidSnapshot)) {
            paidSnapshot=null;progress=0;total=0;pending=ItemStack.EMPTY;printed=false;
        }
    }
    @Override public int getContainerSize(){return SIZE;}
    @Override public boolean isEmpty(){return items.stream().allMatch(ItemStack::isEmpty);}
    @Override public ItemStack getItem(int slot){return slot>=0 && slot<SIZE?items.get(slot):ItemStack.EMPTY;}
    @Override public boolean canPlaceItem(int slot,ItemStack stack){
        return !working() && (slot==SAMPLE?stack.is(CbcGcModItems.TEST_TUBE) && CbcGcSyringeItem.sample(stack)!=null
                :slot==KIT?CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null
                :slot==PAPER && blankPaper(stack));
    }
    private void resetResult(){paidSnapshot=null;progress=0;total=0;pending=ItemStack.EMPTY;printed=false;}
    @Override public ItemStack removeItem(int slot,int amount) {
        if(working())return ItemStack.EMPTY;
        var result=ContainerHelper.removeItem(items,slot,amount);
        if(slot==SAMPLE && !result.isEmpty())resetResult();setChanged();return result;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        if(working())return ItemStack.EMPTY;
        var result=ContainerHelper.takeItem(items,slot);
        if(slot==SAMPLE && !result.isEmpty())resetResult();return result;
    }
    @Override public void setItem(int slot,ItemStack stack) {
        if(working() || slot<0 || slot>=SIZE)return;
        if(slot==SAMPLE)resetResult();items.set(slot,stack);stack.limitSize(slot==KIT || slot==PAPER?64:1);setChanged();
    }
    @Override public boolean stillValid(Player player){return Container.stillValidBlockEntity(this,player);}
    @Override public void clearContent(){if(!working()){items.clear();resetResult();setChanged();}}
    @Override public Component getDisplayName(){return Component.translatable("block.cbc_gc.medical_analyzer");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new CbcGcMedicalAnalyzerMenu(id,inventory,this);}
}
