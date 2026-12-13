package net.mcreator.cbcgc.block.entity;

import java.util.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcLabJournalItem;
import net.mcreator.cbcgc.menu.CbcGcImmuneStationMenu;
import net.minecraft.Util;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;

public final class CbcGcImmuneStationBlockEntity extends CbcGcLabBlockEntity {
    private final NonNullList<ItemStack> items=NonNullList.withSize(5,ItemStack.EMPTY);
    private CbcGcImmuneFormula pending;
    private UUID target=Util.NIL_UUID;
    private int mask,progress;
    public final ContainerData data=new ContainerData() {
        public int get(int i){return switch(i){
            case 0->progress;case 1->working()?pending.ticks():0;case 2->driveSignal();default->0;};}
        public void set(int i,int value){}
        public int getCount(){return 3;}
    };
    public CbcGcImmuneStationBlockEntity(BlockPos pos,BlockState state) {
        super(CbcGcBlockEntities.IMMUNE_STATION.get(),pos,state,5,CbcGcLabDrive.IMMUNE);
    }
    public boolean working(){return pending!=null;}
    public static List<UUID> targets(CompoundTag report) {
        if(!report.hasUUID("Snapshot") || !report.contains("Immune",Tag.TAG_STRING))return List.of();
        var rows=report.getList("Strains",Tag.TAG_COMPOUND);
        var result=new ArrayList<UUID>();
        for(int i=0;i<Math.min(rows.size(),8);i++) {
            var row=rows.getCompound(i);
            if(row.hasUUID("Genome") && row.contains("Protection",Tag.TAG_INT))result.add(row.getUUID("Genome"));
        }
        return result;
    }
    public static boolean accepts(int slot,ItemStack stack) {
        return switch(slot) {
            case 0->stack.is(Items.PAPER) && !targets(CbcGcMedicalReport.get(stack)).isEmpty();
            case 1->stack.is(CbcGcModItems.PURIFIED_AMINO_ACID_KIT) || stack.is(CbcGcModItems.PRECISION_AMINO_ACID_KIT);
            case 2->stack.is(CbcGcModItems.PURIFIED_NUCLEOTIDE_KIT) || stack.is(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT);
            case 3->stack.is(CbcGcModItems.PHARMACY.get("sterile_ampoule"));
            default->false;
        };
    }
    public boolean start(Player player,UUID genome,int selection) {
        var formula=CbcGcImmuneFormula.selection(genome,selection);
        if(!(level instanceof ServerLevel server) || formula==null || !stillValid(player) || !player.isAlive()
                || player.isSpectator() || working() || !getItem(4).isEmpty())return false;
        if(!formula.vaccine()) {
            var report=CbcGcLabJournalItem.validatedReport(player,getItem(0));
            if(report==null || !targets(report).contains(genome) || CbcGcImmuneData.get(server).strainCode(genome).isEmpty())return false;
        }
        for(int i=1;i<=3;i++) {
            var cost=formula.ingredient(i);
            if(!getItem(i).is(cost.getItem()) || getItem(i).getCount()<cost.getCount())return false;
        }
        for(int i=1;i<=3;i++)getItem(i).shrink(formula.ingredient(i).getCount());
        pending=formula;target=genome;mask=selection;progress=0;beginWork();setChanged();return true;
    }
    @Override public void serverTick() {
        if(!(level instanceof ServerLevel server) || !working() || !powered() || !getItem(4).isEmpty())return;
        progress=advance(progress,pending.ticks());
        if(progress>=pending.ticks()) {
            var result=pending.ingredient(4);
            var ticket=pending.vaccine()?Util.NIL_UUID:CbcGcImmuneData.get(server).sealSerum(target,mask);
            result.set(CbcGcModDataComponents.IMMUNE_DOSE,new CbcGcImmuneDose(pending.pair(),target,ticket));
            items.set(4,result);
            pending=null;mask=progress=0;target=Util.NIL_UUID;
        }
        setChanged();
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.write(tag,provider,packet);if(packet)return;
        ContainerHelper.saveAllItems(tag,items,provider);
        if(working()) {
            tag.putUUID("Target",target);tag.putInt("Selection",mask);tag.putInt("Progress",progress);
        }
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.read(tag,provider,packet);if(packet)return;
        items.clear();ContainerHelper.loadAllItems(tag,items,provider);
        target=tag.hasUUID("Target")?tag.getUUID("Target"):Util.NIL_UUID;
        mask=tag.getInt("Selection");
        pending=tag.hasUUID("Target")?CbcGcImmuneFormula.selection(target,mask):null;
        progress=working()?Math.clamp(tag.getInt("Progress"),0,pending.ticks()-1):0;
    }
    @Override public int getContainerSize(){return items.size();}
    @Override public boolean isEmpty(){return items.stream().allMatch(ItemStack::isEmpty);}
    @Override public ItemStack getItem(int slot){return items.get(slot);}
    @Override public boolean canPlaceItem(int slot,ItemStack stack){return !working() && accepts(slot,stack);}
    @Override public ItemStack removeItem(int slot,int amount) {
        if(working())return ItemStack.EMPTY;
        var out=ContainerHelper.removeItem(items,slot,amount);setChanged();return out;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        return working()?ItemStack.EMPTY:ContainerHelper.takeItem(items,slot);
    }
    @Override public void setItem(int slot,ItemStack stack) {
        if(working() || !stack.isEmpty() && !accepts(slot,stack))return;
        items.set(slot,stack);stack.limitSize(slot==0?1:64);setChanged();
    }
    @Override public void clearContent(){if(!working()){items.clear();setChanged();}}
    @Override public boolean stillValid(Player player){return Container.stillValidBlockEntity(this,player);}
    @Override public Component getDisplayName(){return Component.translatable("block.cbc_gc.immune_station");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new CbcGcImmuneStationMenu(id,inventory,this);}
}
