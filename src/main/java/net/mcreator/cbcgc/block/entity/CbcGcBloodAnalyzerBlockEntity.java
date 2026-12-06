package net.mcreator.cbcgc.block.entity;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.mcreator.cbcgc.bio.CbcGcBloodModulePools;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.*;
import net.mcreator.cbcgc.menu.CbcGcBloodAnalyzerMenu;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Four physical slots, one persisted future result. Outputs are reserved before spending anything. */
public final class CbcGcBloodAnalyzerBlockEntity extends KineticBlockEntity implements Container, MenuProvider {
    public static final int INPUT=0,KIT=1,MODULE=2,TUBE=3,SIZE=4;
    private final NonNullList<ItemStack> items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
    private ItemStack pending=ItemStack.EMPTY;
    private int progress,total;
    private boolean legacySyringeOperation;
    public final ContainerData data=new ContainerData() {
        public int get(int i) { return switch(i) { case 0->progress; case 1->total; case 2->working()?1:0; case 3->CbcGcBioConfig.analysisCost(); default->0; }; }
        public void set(int i,int value) { if(i==0) progress=value; if(i==1) total=value; }
        public int getCount() { return 4; }
    };
    public CbcGcBloodAnalyzerBlockEntity(BlockPos pos,BlockState state) { super(CbcGcBlockEntities.BLOOD_ANALYZER.get(),pos,state); }
    public boolean working() { return !pending.isEmpty(); }
    public boolean start(Player player) {
        if(level==null || level.isClientSide || !stillValid(player) || working()) return false;
        if(!items.get(MODULE).isEmpty() || !items.get(TUBE).isEmpty()) return reject(player,"output_full");
        var input=items.get(INPUT);
        var blood=CbcGcSyringeItem.sample(input);
        if(!input.is(CbcGcModItems.TEST_TUBE.get()) || input.getCount()!=1 || blood==null) return reject(player,"sample");
        if(blood.donorType().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"))) return reject(player,"player");
        var kit=CbcGcBioKitItem.kit(items.get(KIT),CbcGcBioKitItem.Kind.NUCLEOTIDE);
        if(kit==null
                || items.get(KIT).getCount()<CbcGcBioConfig.analysisCost()) return reject(player,"kits");
        var rolled=CbcGcBloodModulePools.roll(blood.donorType(),kit.quality(),level.random);
        if(rolled==null) return reject(player,"unsupported");
        pending=CbcGcModuleItem.create(rolled);legacySyringeOperation=false;
        items.get(KIT).shrink(CbcGcBioConfig.analysisCost());
        progress=0; total=CbcGcBioConfig.analysisTicks(); setChanged(); return true;
    }
    private boolean reject(Player player,String reason) {
        player.displayClientMessage(Component.translatable("message.cbc_gc.analyzer."+reason),true); return false;
    }
    @Override public void tick() {
        super.tick();
        serverTick();
    }
    public void serverTick() {
        if(level==null || level.isClientSide || !working() || getSpeed()==0) return;
        progress=Math.min(total,progress+1);
        if(progress>=total) {
            if(!items.get(MODULE).isEmpty() || !items.get(TUBE).isEmpty()) { progress=total; setChanged(); return; }
            var tube=items.get(INPUT).copyWithCount(1);
            if(CbcGcSyringeItem.sample(tube)==null) return;
            if(tube.is(CbcGcModItems.TEST_TUBE))net.mcreator.cbcgc.bio.CbcGcTubePathogens.empty(tube);
            else if(legacySyringeOperation && tube.is(CbcGcModItems.SYRINGE))net.mcreator.cbcgc.bio.CbcGcSyringePathogens.empty(tube);
            else return;
            items.set(INPUT,ItemStack.EMPTY); items.set(MODULE,pending); items.set(TUBE,tube);
            pending=ItemStack.EMPTY; progress=total;legacySyringeOperation=false;
        }
        setChanged();
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.write(tag,registries,packet); ContainerHelper.saveAllItems(tag,items,registries);
        if(!pending.isEmpty()) tag.put("PendingModule",pending.save(registries));
        tag.putInt("AnalysisProgress",progress); tag.putInt("AnalysisTotal",total);
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.read(tag,registries,packet); items.clear(); ContainerHelper.loadAllItems(tag,items,registries);
        pending=ItemStack.parseOptional(registries,tag.getCompound("PendingModule"));
        if(CbcGcModuleItem.data(pending)==null) pending=ItemStack.EMPTY;
        // An already-paid operation from an older save finishes once, without converting or losing its syringe.
        legacySyringeOperation=working() && items.get(INPUT).is(CbcGcModItems.SYRINGE) && CbcGcSyringeItem.sample(items.get(INPUT))!=null;
        total=Math.max(1,Math.min(30000,tag.getInt("AnalysisTotal")));
        progress=Math.max(0,Math.min(total,tag.getInt("AnalysisProgress")));
    }
    @Override public int getContainerSize() { return SIZE; }
    @Override public boolean canPlaceItem(int slot,ItemStack stack) {
        return !working() && (slot==INPUT?stack.is(CbcGcModItems.TEST_TUBE) && CbcGcSyringeItem.sample(stack)!=null
                :slot==KIT && CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null);
    }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return slot>=0&&slot<SIZE?items.get(slot):ItemStack.EMPTY; }
    @Override public ItemStack removeItem(int slot,int amount) {
        if(working()) return ItemStack.EMPTY;
        var result=ContainerHelper.removeItem(items,slot,amount); setChanged(); return result;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) { return working()?ItemStack.EMPTY:ContainerHelper.takeItem(items,slot); }
    @Override public void setItem(int slot,ItemStack stack) {
        if(working() || slot<0 || slot>=SIZE) return;
        items.set(slot,stack); stack.limitSize(slot==KIT?64:1); setChanged();
    }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this,player); }
    @Override public void clearContent() { if(!working()) { items.clear(); setChanged(); } }
    @Override public Component getDisplayName() { return Component.translatable("block.cbc_gc.blood_analyzer"); }
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player) { return new CbcGcBloodAnalyzerMenu(id,inventory,this); }
    @Override public void setChanged() {
        super.setChanged();
        if(level instanceof net.minecraft.server.level.ServerLevel server) {
            for(var player:server.players()) {
                if(player.containerMenu instanceof CbcGcBloodAnalyzerMenu menu && menu.isFor(this)) menu.broadcastChanges();
            }
        }
    }
}
