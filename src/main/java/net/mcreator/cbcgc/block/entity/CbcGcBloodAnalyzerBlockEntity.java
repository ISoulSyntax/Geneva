package net.mcreator.cbcgc.block.entity;

import net.mcreator.cbcgc.bio.CbcGcBloodModulePools;
import net.mcreator.cbcgc.bio.CbcGcBioQuality;
import net.mcreator.cbcgc.bio.CbcGcModuleData;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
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
public final class CbcGcBloodAnalyzerBlockEntity extends CbcGcLabBlockEntity {
    public static final int INPUT=0,KIT=1,MODULE=2,TUBE=3,SIZE=4;
    public static final int UPGRADED=1, RETAINED=2, LOST=3, DATA_SIZE=6;
    private final NonNullList<ItemStack> items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
    private ItemStack pending=ItemStack.EMPTY;
    private int upgradePlan,upgradeResult,paidCost;
    private int progress,total;
    private boolean legacySyringeOperation;
    public final ContainerData data=new ContainerData() {
        public int get(int i) { return switch(i) {
            case 0->progress;
            case 1->working()?total:CbcGcBioConfig.analysisTicks();
            case 2->working()?1:0;
            case 3->working() || upgradeResult!=0?paidCost:cost();
            case 4->driveSignal();
            case 5->upgradeResult;
            default->0;
        }; }
        public void set(int i,int value) { if(i==0) progress=value; if(i==1) total=value; }
        public int getCount() { return DATA_SIZE; }
    };
    public CbcGcBloodAnalyzerBlockEntity(BlockPos pos,BlockState state) { super(CbcGcBlockEntities.BLOOD_ANALYZER.get(),pos,state,SIZE,CbcGcLabDrive.EXTRACTOR); }
    public boolean working() { return upgradePlan!=0 || !pending.isEmpty(); }
    private int cost() {
        var module=CbcGcModuleItem.data(items.get(INPUT));
        return module==null?CbcGcBioConfig.analysisCost():CbcGcBioConfig.upgradeCost(module.level());
    }
    public boolean start(Player player) {
        if(level==null || level.isClientSide || !stillValid(player) || working()) return false;
        if(!items.get(MODULE).isEmpty() || !items.get(TUBE).isEmpty()) return reject(player,"output_full");
        var input=items.get(INPUT);
        var module=CbcGcModuleItem.data(input);
        if(input.getCount()!=1 || !validSlot(INPUT,input))return reject(player,"sample");
        if(module!=null && module.level()>=5)return reject(player,"max");
        var kit=CbcGcBioKitItem.kit(items.get(KIT),CbcGcBioKitItem.Kind.NUCLEOTIDE);
        int cost=cost();
        if(kit==null || items.get(KIT).getCount()<cost) return reject(player,"kits");
        if(module!=null) {
            upgradePlan=level.random.nextInt(100)<CbcGcBioQuality.upgradeChance(module.level())
                    ?UPGRADED:kit.quality().loses(level.random)?LOST:RETAINED;
        } else {
            var blood=CbcGcSyringeItem.sample(input);
            var rolled=CbcGcBloodModulePools.roll(blood.donorType(),kit.quality(),level.random);
            if(rolled==null) return reject(player,"unsupported");
            pending=CbcGcModuleItem.create(rolled);
        }
        legacySyringeOperation=false;upgradeResult=0;paidCost=cost;
        items.get(KIT).shrink(cost);
        progress=0; beginWork(); total=CbcGcBioConfig.analysisTicks(); setChanged(); return true;
    }
    private boolean reject(Player player,String reason) {
        player.displayClientMessage(Component.translatable("message.cbc_gc.analyzer."+reason),true); return false;
    }
    @Override public void serverTick() {
        if(level==null || level.isClientSide || !working() || !powered()) return;
        progress=advance(progress,total);
        if(progress>=total) {
            if(!items.get(MODULE).isEmpty() || !items.get(TUBE).isEmpty()) { progress=total; setChanged(); return; }
            if(upgradePlan!=0) {
                var stack=items.get(INPUT);
                var module=CbcGcModuleItem.data(stack);
                if(module==null || module.level()>=5)return;
                if(upgradePlan==UPGRADED)stack.set(CbcGcModDataComponents.PATHOGEN_MODULE,
                        new CbcGcModuleData(module.moduleId(),module.level()+1,module.sourceMob(),module.unique(),module.dataVersion()));
                if(upgradePlan!=LOST)items.set(MODULE,stack);
                items.set(INPUT,ItemStack.EMPTY);
                upgradeResult=upgradePlan;upgradePlan=0;
                setChanged();return;
            }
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
        super.write(tag,registries,packet);
        if(packet) {
            // Only physical items have icons. Do not send the pending roll.
            var input=CbcGcModuleItem.data(items.get(INPUT));
            if(input!=null)tag.putString("LabInput",input.moduleId());
            var module=CbcGcModuleItem.data(items.get(MODULE));
            if(module!=null)tag.putString("LabModule",module.moduleId());
            return;
        }
        ContainerHelper.saveAllItems(tag,items,registries);
        if(!pending.isEmpty()) tag.put("PendingModule",pending.save(registries));
        if(upgradePlan!=0)tag.putInt("UpgradePlan",upgradePlan);
        if(working() || upgradeResult!=0)tag.putInt("PaidCost",paidCost);
        if(upgradeResult!=0)tag.putInt("UpgradeResult",upgradeResult);
        tag.putInt("AnalysisProgress",progress); tag.putInt("AnalysisTotal",total);
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.read(tag,registries,packet);
        if(packet) {
            if(!display(INPUT).isEmpty() && tag.contains("LabInput"))
                display(INPUT).set(DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(
                        net.mcreator.cbcgc.bio.CbcGcPathogenModules.indexOf(tag.getString("LabInput"))+1));
            if(!display(MODULE).isEmpty() && tag.contains("LabModule"))
                display(MODULE).set(DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(
                        net.mcreator.cbcgc.bio.CbcGcPathogenModules.indexOf(tag.getString("LabModule"))+1));
            return;
        }
        items.clear(); ContainerHelper.loadAllItems(tag,items,registries);
        pending=ItemStack.parseOptional(registries,tag.getCompound("PendingModule"));
        if(CbcGcModuleItem.data(pending)==null) pending=ItemStack.EMPTY;
        var module=CbcGcModuleItem.data(items.get(INPUT));
        int plan=tag.getInt("UpgradePlan");
        upgradePlan=pending.isEmpty() && module!=null && module.level()<5 && plan>=UPGRADED && plan<=LOST?plan:0;
        upgradeResult=working()?0:Math.clamp(tag.getInt("UpgradeResult"),0,LOST);
        paidCost=tag.contains("PaidCost")?tag.getInt("PaidCost"):CbcGcBioConfig.analysisCost();
        // An already-paid operation from an older save finishes once, without converting or losing its syringe.
        legacySyringeOperation=working() && items.get(INPUT).is(CbcGcModItems.SYRINGE) && CbcGcSyringeItem.sample(items.get(INPUT))!=null;
        total=Math.max(1,Math.min(30000,tag.getInt("AnalysisTotal")));
        progress=Math.max(0,Math.min(total,tag.getInt("AnalysisProgress")));
    }
    @Override public int getContainerSize() { return SIZE; }
    @Override public boolean canPlaceItem(int slot,ItemStack stack) {
        return !working() && validSlot(slot,stack);
    }
    public static boolean validSlot(int slot,ItemStack stack) {
        if(slot==INPUT) {
            if(CbcGcModuleItem.data(stack)!=null)return true;
            var sample=CbcGcSyringeItem.sample(stack);
            return stack.is(CbcGcModItems.TEST_TUBE) && sample!=null && CbcGcBloodModulePools.hostile(sample.donorType());
        }
        return slot==KIT && CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null;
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
        if(slot==INPUT && !stack.isEmpty())upgradeResult=0;
        items.set(slot,stack); stack.limitSize(slot==KIT?64:1); setChanged();
    }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this,player); }
    @Override public void clearContent() { if(!working()) { items.clear(); setChanged(); } }
    @Override public Component getDisplayName() { return Component.translatable("block.cbc_gc.blood_analyzer"); }
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player) { return new CbcGcBloodAnalyzerMenu(id,inventory,this); }
    @Override public void setChanged() {
        if(upgradeResult!=LOST && items.get(MODULE).isEmpty())upgradeResult=0;
        super.setChanged();
        if(level instanceof net.minecraft.server.level.ServerLevel server) {
            for(var player:server.players()) {
                if(player.containerMenu instanceof CbcGcBloodAnalyzerMenu menu && menu.isFor(this)) menu.broadcastChanges();
            }
        }
    }
}
