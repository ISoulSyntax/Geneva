package net.mcreator.cbcgc.block.entity;

import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.diagnostic.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.mcreator.cbcgc.menu.CbcGcMolecularAnalyzerMenu;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;

/** Paid fixed-duration measurement. Pending output is frozen on start and withheld until completion. */
public final class CbcGcMolecularAnalyzerBlockEntity extends CbcGcLabBlockEntity {
    public static final int SAMPLE=0,REFERENCE=1,KIT=2,PAPER=3,OUTPUT=4,SIZE=5,WORK_TICKS=2400;
    private final NonNullList<ItemStack> items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
    private ItemStack pending=ItemStack.EMPTY;
    private int progress;
    public final ContainerData data=new ContainerData() {
        public int get(int i){return i==0?progress:i==1?WORK_TICKS:i==2?(working()?1:0):i==3?driveSignal():0;}
        public void set(int i,int value){if(i==0)progress=value;}
        public int getCount(){return 4;}
    };
    public CbcGcMolecularAnalyzerBlockEntity(BlockPos pos,BlockState state){super(CbcGcBlockEntities.MOLECULAR_ANALYZER.get(),pos,state,SIZE,CbcGcLabDrive.MOLECULAR);}
    public boolean working(){return !pending.isEmpty();}
    public static boolean accepts(int slot,ItemStack stack) {
        return slot==SAMPLE?stack.is(CbcGcModItems.TEST_TUBE) && CbcGcTubePathogens.blood(stack)!=null
                :slot==REFERENCE?stack.is(CbcGcModItems.SAFE_REFERENCE)
                :slot==KIT?CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null
                :slot==PAPER && net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.blankPaper(stack);
    }
    public boolean activate(Player player) {
        if(!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer examiner)
                || !stillValid(player) || player.isSpectator() || working())return false;
        if(!items.get(OUTPUT).isEmpty())return reject(player,"output");
        if(!accepts(KIT,items.get(KIT)))return reject(player,"kit");
        if(!accepts(PAPER,items.get(PAPER)))return reject(player,"paper");
        var reading=CbcGcMolecularAnalysis.inspect(server,items.get(SAMPLE),items.get(REFERENCE));
        if(reading.failure()!=CbcGcMolecularAnalysis.Failure.NONE)
            return reject(player,reading.failure().name().toLowerCase(java.util.Locale.ROOT));
        var blood=CbcGcTubePathogens.blood(items.get(SAMPLE));
        var collected=CbcGcImmuneData.get(server).molecularTime(blood);
        if(collected.isEmpty())return reject(player,"sample");
        var report=CbcGcDiagnosticReports.get(server).issueMolecular(blood,examiner,
                CbcGcSafeReferences.token(items.get(REFERENCE)).orElseThrow(),reading.units(),collected.getAsLong());
        pending=CbcGcDiagnosticReports.paper(report);progress=0;beginWork();
        items.get(KIT).shrink(1);items.get(PAPER).shrink(1);setChanged();
        if(getSpeed()==0)player.displayClientMessage(Component.translatable("reference.cbc_gc.paused"),false);
        return true;
    }
    private boolean reject(Player player,String reason) {
        player.displayClientMessage(Component.translatable("molecular.cbc_gc.missing_"+reason),false);return false;
    }
    @Override public void serverTick() {
        if(level==null || level.isClientSide || !working() || !powered())return;
        progress=advance(progress,WORK_TICKS);
        if(progress>=WORK_TICKS && items.get(OUTPUT).isEmpty()){items.set(OUTPUT,pending);pending=ItemStack.EMPTY;}
        setChanged();
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.write(tag,provider,packet);if(packet)return;
        ContainerHelper.saveAllItems(tag,items,provider);
        tag.putInt("MolecularProgress",progress);
        if(!pending.isEmpty())tag.put("MolecularPending",pending.save(provider));
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.read(tag,provider,packet);if(packet)return;
        items.clear();ContainerHelper.loadAllItems(tag,items,provider);
        progress=Math.max(0,Math.min(WORK_TICKS,tag.getInt("MolecularProgress")));
        pending=ItemStack.parseOptional(provider,tag.getCompound("MolecularPending"));
        if(!pending.is(Items.PAPER) || !CbcGcMolecularAnalysis.isReport(CbcGcMedicalReport.get(pending)))pending=ItemStack.EMPTY;
    }
    @Override public int getContainerSize(){return SIZE;}
    @Override public boolean isEmpty(){return items.stream().allMatch(ItemStack::isEmpty);}
    @Override public ItemStack getItem(int slot){return slot>=0 && slot<SIZE?items.get(slot):ItemStack.EMPTY;}
    @Override public boolean canPlaceItem(int slot,ItemStack stack){return !working() && accepts(slot,stack);}
    @Override public ItemStack removeItem(int slot,int amount) {
        if(working() || slot<0 || slot>=SIZE)return ItemStack.EMPTY;
        var result=ContainerHelper.removeItem(items,slot,amount);setChanged();return result;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        return working() || slot<0 || slot>=SIZE?ItemStack.EMPTY:ContainerHelper.takeItem(items,slot);
    }
    @Override public void setItem(int slot,ItemStack stack) {
        if(working() || slot<0 || slot>=SIZE || slot!=OUTPUT && !stack.isEmpty() && !accepts(slot,stack))return;
        items.set(slot,stack);stack.limitSize(slot==KIT || slot==PAPER?64:1);setChanged();
    }
    @Override public void clearContent(){if(!working()){items.clear();setChanged();}}
    @Override public boolean stillValid(Player player){return Container.stillValidBlockEntity(this,player);}
    @Override public Component getDisplayName(){return Component.translatable("block.cbc_gc.molecular_analyzer");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new CbcGcMolecularAnalyzerMenu(id,inventory,this);}
}
