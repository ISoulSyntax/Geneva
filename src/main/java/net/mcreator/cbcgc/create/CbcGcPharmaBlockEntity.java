package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcTreatmentItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import java.util.List;

public final class CbcGcPharmaBlockEntity extends KineticBlockEntity {
    final CbcGcPharmaStation station;
    private final FluidTank tank;
    private RecipeManager manager;
    private ResourceLocation active;
    private CbcGcPharmaRecipe selected;
    private boolean dirty=true,blocked;
    private double progress;
    private float shaftAngle;

    final ItemStackHandler input=new ItemStackHandler(4) {
        @Override protected void onContentsChanged(int slot) { changed(); }
        @Override public boolean isItemValid(int slot,ItemStack stack) {
            if(level==null || stack.isEmpty())return false;
            for(var row:level.getRecipeManager().getAllRecipesFor(station.type))
                for(var ingredient:row.value().getIngredients())if(ingredient.test(stack))return true;
            return false;
        }
        @Override public ItemStack insertItem(int slot,ItemStack stack,boolean simulate) {
            if(getStackInSlot(slot).isEmpty()) {
                boolean tablet=stack.getItem() instanceof CbcGcTreatmentItem medicine && medicine.looseTablet();
                int same=0;
                for(int i=0;i<getSlots();i++) {
                    var other=getStackInSlot(i);
                    if(other.isEmpty())continue;
                    if(other.is(stack.getItem()))same+=other.getCount();
                    else if(station==CbcGcPharmaStation.PACKER) {
                        boolean otherTablet=other.getItem() instanceof CbcGcTreatmentItem m && m.looseTablet();
                        // Keep tablet batches homogeneous and leave room for the foil.
                        if((tablet && !other.is(CbcGcModItems.PHARMACY.get("blister_stock").get()))
                                || (otherTablet && !stack.is(CbcGcModItems.PHARMACY.get("blister_stock").get())))return stack;
                    }
                }
                if(same>=(tablet?CbcGcTreatmentItem.CAPACITY:1))return stack;
            }
            return super.insertItem(slot,stack,simulate);
        }
    };
    final ItemStackHandler output=new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int slot) { changed(); }
    };
    private final IItemHandler automation;
    private final class StationInventory extends CombinedInvWrapper {
        StationInventory() { super(output,input); }
        @Override public boolean isItemValid(int slot,ItemStack stack) { return slot>0 && super.isItemValid(slot,stack); }
        @Override public ItemStack insertItem(int slot,ItemStack stack,boolean simulate) {
            return slot==0?stack:super.insertItem(slot,stack,simulate);
        }
        @Override public ItemStack extractItem(int slot,int amount,boolean simulate) {
            return slot==0?super.extractItem(slot,amount,simulate):ItemStack.EMPTY;
        }
    }
    public CbcGcPharmaBlockEntity(BlockPos pos,BlockState state) {
        super(CbcGcBlockEntities.PHARMA.get(),pos,state);
        station=((CbcGcPharmaBlock)state.getBlock()).station;
        input.setSize(station.inputSlots());
        automation=new StationInventory();
        tank=station==CbcGcPharmaStation.AUTOCLAVE?new FluidTank(4000,f->f.is(CbcGcModFluids.FILTERED_WATER.get())) {
            @Override protected void onContentsChanged() { changed(); }
        }:null;
    }
    public FluidTank water() { return tank; }
    public IItemHandler items() { return automation; }
    private void changed() { dirty=true;setChanged(); }
    @Override public float calculateStressApplied() { return lastStressApplied=station.stress; }
    private float rotation() { return isOverStressed()?0:getSpeed()*.3F; }
    float angle(float partial) { return shaftAngle+partial*rotation(); }
    boolean working() { return active!=null && !blocked && rotation()!=0; }
    @Override public void tick() {
        super.tick();
        if(level==null)return;
        if(level.isClientSide) {
            shaftAngle=angle(1)%360F;
            return;
        }
        if(dirty || manager!=level.getRecipeManager()) {
            manager=level.getRecipeManager();
            select();
            dirty=false;
            sendData();
        }
        if(selected==null || !working())return;
        progress+=Math.min(4,Math.abs(getSpeed())/64D);
        setChanged();
        if(progress>=Math.max(20,selected.getProcessingDuration())) {
            selected.evaluate(this,true);
            progress=0;
            dirty=true;
        }
    }
    private void select() {
        selected=null;
        blocked=false;
        ResourceLocation next=null;
        for(var row:manager.getAllRecipesFor(station.type)) {
            if(next!=null && row.id().compareTo(next)>=0)continue;
            switch(row.value().evaluate(this,false)) {
                case READY -> { selected=row.value();next=row.id(); }
                case BLOCKED -> blocked=true;
                default -> {}
            }
        }
        if(selected!=null)blocked=false;
        if(next==null || !next.equals(active))progress=0;
        active=next;
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider lookup,boolean clientPacket) {
        super.write(tag,lookup,clientPacket);
        tag.put("Input",input.serializeNBT(lookup));
        tag.put("Output",output.serializeNBT(lookup));
        if(tank!=null)tag.put("Water",tank.writeToNBT(lookup,new CompoundTag()));
        if(active!=null)tag.putString("Recipe",active.toString());
        if(clientPacket)tag.putBoolean("Blocked",blocked);
        else tag.putDouble("Progress",progress);
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider lookup,boolean clientPacket) {
        super.read(tag,lookup,clientPacket);
        var savedInput=tag.getCompound("Input").copy();
        // ItemStackHandler would otherwise shrink a pre-blister packer back to four slots.
        savedInput.putInt("Size",station.inputSlots());
        input.deserializeNBT(lookup,savedInput);
        output.deserializeNBT(lookup,tag.getCompound("Output"));
        if(tank!=null)tank.readFromNBT(lookup,tag.getCompound("Water"));
        active=ResourceLocation.tryParse(tag.getString("Recipe"));
        blocked=tag.getBoolean("Blocked");
        progress=Math.max(0,tag.getDouble("Progress"));
        dirty=true;
    }
    @Override public boolean addToGoggleTooltip(List<Component> lines,boolean sneaking) {
        CreateLang.builder().add(getBlockState().getBlock().getName()).forGoggles(lines);
        String status=isOverStressed()?"overstress":getSpeed()==0?"stopped":blocked?"blocked":active==null?"missing":null;
        CreateLang.builder().add(Component.translatable(status==null?"goggles.cbc_gc.pharma.running":
                "goggles.cbc_gc.filter_basin."+status).withStyle(status==null?ChatFormatting.GREEN:ChatFormatting.YELLOW))
                .forGoggles(lines,1);
        if(tank!=null)CreateLang.builder().add(Component.translatable("goggles.cbc_gc.filter_basin.input",
                Component.translatable("fluid_type.cbc_gc.filtered_water"),tank.getFluidAmount(),tank.getCapacity()))
                .forGoggles(lines,1);
        for(int i=0;i<automation.getSlots();i++) {
            var stack=automation.getStackInSlot(i);
            if(!stack.isEmpty())CreateLang.builder().add(Component.literal(i==0?"← ":"→ ")
                    .append(stack.getHoverName()).append(" ×"+stack.getCount())
                    .withStyle(i==0?ChatFormatting.GREEN:ChatFormatting.GRAY)).forGoggles(lines,1);
        }
        super.addToGoggleTooltip(lines,sneaking);
        return true;
    }
}
