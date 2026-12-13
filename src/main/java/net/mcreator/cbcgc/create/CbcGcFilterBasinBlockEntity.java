package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.*;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/** Independent input/output tanks: ordinary water can never be extracted as filtered water. */
public final class CbcGcFilterBasinBlockEntity extends KineticBlockEntity {
    public static final int CAPACITY=4000;
    public final FluidTank input=new FluidTank(CAPACITY) {
        @Override protected void onContentsChanged() { changed(); }
    };
    public final FluidTank output=new FluidTank(CAPACITY) {
        @Override protected void onContentsChanged() { changed(); }
    };
    public final ItemStackHandler inputItems=new ItemStackHandler(9) {
        @Override protected void onContentsChanged(int slot) { changed(); }
        @Override public boolean isItemValid(int slot,ItemStack stack) {
            if(level==null || stack.isEmpty())return false;
            for(var recipe:level.getRecipeManager().getAllRecipesFor(CbcGcRecipeTypes.FILTERING))
                for(var ingredient:recipe.value().getIngredients())if(ingredient.test(stack))return true;
            return false;
        }
    };
    public final ItemStackHandler outputItems=inventory();
    public final ItemStackHandler activeFilter=new ItemStackHandler(1) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override protected void onContentsChanged(int slot) { changed(); }
    };
    private final IItemHandler items=new CombinedInvWrapper(outputItems,inputItems) {
        @Override public boolean isItemValid(int slot,ItemStack stack) {
            return slot>=outputItems.getSlots() && super.isItemValid(slot,stack);
        }
        @Override public net.minecraft.world.item.ItemStack insertItem(int slot,net.minecraft.world.item.ItemStack stack,boolean simulate) {
            return slot<outputItems.getSlots()?stack:super.insertItem(slot,stack,simulate);
        }
        @Override public net.minecraft.world.item.ItemStack extractItem(int slot,int amount,boolean simulate) {
            return slot<outputItems.getSlots()?super.extractItem(slot,amount,simulate):net.minecraft.world.item.ItemStack.EMPTY;
        }
    };
    private final IFluidHandler fluids=new IFluidHandler() {
        @Override public int getTanks() { return 2; }
        @Override public FluidStack getFluidInTank(int tank) { return tank==0?output.getFluid():input.getFluid(); }
        @Override public int getTankCapacity(int tank) { return CAPACITY; }
        @Override public boolean isFluidValid(int tank,FluidStack stack) {
            return tank==0?stack.is(net.mcreator.cbcgc.init.CbcGcModFluids.FILTERED_WATER.get()):stack.is(net.minecraft.world.level.material.Fluids.WATER);
        }
        @Override public int fill(FluidStack stack,FluidAction action) {
            if(stack.is(net.mcreator.cbcgc.init.CbcGcModFluids.FILTERED_WATER.get()))return output.fill(stack,action);
            return stack.is(net.minecraft.world.level.material.Fluids.WATER)?input.fill(stack,action):0;
        }
        @Override public FluidStack drain(int amount,FluidAction action) {
            return output.drain(amount,action);
        }
        @Override public FluidStack drain(FluidStack stack,FluidAction action) {
            return output.drain(stack,action);
        }
    };
    private double progress;
    private float rotorAngle;
    private ResourceLocation activeRecipe;
    public CbcGcFilterBasinBlockEntity(BlockPos pos,BlockState state) {
        super(CbcGcBlockEntities.FILTER_BASIN.get(),pos,state);
    }
    private ItemStackHandler inventory() {
        return new ItemStackHandler(9) { @Override protected void onContentsChanged(int slot) { changed(); } };
    }
    private boolean dirty=true,blocked;
    private RecipeManager manager;
    private CbcGcFilteringRecipe selected;
    void changed() { dirty=true;setChanged(); }
    public IFluidHandler fluidHandler() { return fluids; }
    public IItemHandler itemHandler() { return items; }
    public double progress() { return progress; }
    @Override public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip,boolean sneaking) {
        var text=net.minecraft.network.chat.Component.translatable("block.cbc_gc.filter_basin")
                .withStyle(net.minecraft.ChatFormatting.GRAY);
        gogglesLine(tooltip,text,0);
        String status=isOverStressed()?"overstress":getSpeed()==0?"stopped":blocked?"blocked":activeRecipe==null?"missing":"running";
        gogglesLine(tooltip,net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin."+status)
                .withStyle(status.equals("running")?net.minecraft.ChatFormatting.GREEN:net.minecraft.ChatFormatting.YELLOW),1);
        tankTooltip(tooltip,"goggles.cbc_gc.filter_basin.input",input);
        tankTooltip(tooltip,"goggles.cbc_gc.filter_basin.output",output);
        var filter=installedFilter();
        gogglesLine(tooltip,net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin.filter",
                filter.isEmpty()?net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin.empty"):filter.getHoverName())
                .withStyle(net.minecraft.ChatFormatting.GRAY),1);
        gogglesLine(tooltip,net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin.count",
                filterCount()).withStyle(net.minecraft.ChatFormatting.GRAY),1);
        gogglesLine(tooltip,net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin.uses",
                CbcGcFilterCartridge.remaining(filter),CbcGcFilterCartridge.USES)
                .withStyle(net.minecraft.ChatFormatting.AQUA),1);
        int spent=0;
        for(int i=0;i<outputItems.getSlots();i++)
            if(outputItems.getStackInSlot(i).is(net.mcreator.cbcgc.init.CbcGcModItems.SPENT_LABORATORY_FILTER.get()))
                spent+=outputItems.getStackInSlot(i).getCount();
        gogglesLine(tooltip,net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin.spent",spent)
                .withStyle(net.minecraft.ChatFormatting.GRAY),1);
        // Keep Create's normal kinetic/stress information as well.
        if(net.neoforged.fml.loading.FMLEnvironment.dist==net.neoforged.api.distmarker.Dist.CLIENT)
            super.addToGoggleTooltip(tooltip,sneaking);
        return true;
    }
    private static void tankTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip,String key,FluidTank tank) {
        var fluid=tank.getFluid();
        gogglesLine(tooltip,net.minecraft.network.chat.Component.translatable(key,
                fluid.isEmpty()?net.minecraft.network.chat.Component.translatable("goggles.cbc_gc.filter_basin.empty"):fluid.getHoverName(),
                tank.getFluidAmount(),CAPACITY).withStyle(net.minecraft.ChatFormatting.AQUA),1);
    }
    private static void gogglesLine(java.util.List<net.minecraft.network.chat.Component> tooltip,
                                    net.minecraft.network.chat.Component text,int indent) {
        if(net.neoforged.fml.loading.FMLEnvironment.dist==net.neoforged.api.distmarker.Dist.CLIENT)
            com.simibubi.create.foundation.utility.CreateLang.builder().add(text).forGoggles(tooltip,indent);
        else tooltip.add(net.minecraft.network.chat.Component.literal(" ".repeat(4+indent)).append(text));
    }
    /** The installed input cartridge only, never unrelated ingredients or spent output. */
    public net.minecraft.world.item.ItemStack installedFilter() {
        if(!activeFilter.getStackInSlot(0).isEmpty())return activeFilter.getStackInSlot(0).copy();
        var filter=net.mcreator.cbcgc.init.CbcGcFoundationMaterials.item("laboratory_filter");
        var selected=net.minecraft.world.item.ItemStack.EMPTY;
        for(int slot=0;slot<inputItems.getSlots();slot++)
            if(inputItems.getStackInSlot(slot).is(filter) && (selected.isEmpty() ||
                    CbcGcFilterCartridge.remaining(inputItems.getStackInSlot(slot))<CbcGcFilterCartridge.remaining(selected)))
                selected=inputItems.getStackInSlot(slot).copyWithCount(1);
        return selected;
    }
    public int filterCount() {
        int count=activeFilter.getStackInSlot(0).getCount();
        var filter=net.mcreator.cbcgc.init.CbcGcFoundationMaterials.item("laboratory_filter");
        for(int i=0;i<inputItems.getSlots();i++)
            if(inputItems.getStackInSlot(i).is(filter))count+=inputItems.getStackInSlot(i).getCount();
        return count;
    }
    public float rotorAngle(float partial) { return rotorAngle+(isOverStressed()?0:getSpeed()*.3F*partial); }
    @Override public float calculateStressApplied() { lastStressApplied=8F;return lastStressApplied; }
    @Override public void tick() {
        super.tick();
        if(level!=null && level.isClientSide) {
            rotorAngle=(rotorAngle+(isOverStressed()?0:getSpeed()*.3F))%360F;
            return;
        }
        if(level==null)return;
        // Server reload replaces the recipe manager. Never reuse a plan across reloads or input changes.
        if(dirty || manager!=level.getRecipeManager()) {
            manager=level.getRecipeManager();
            selectRecipe();
            dirty=false;
            sendData();
        }
        if(selected==null || getSpeed()==0 || isOverStressed())return;
        progress+=Math.min(4,Math.abs(getSpeed())/64D);
        setChanged();
        if(progress>=Math.max(20,selected.getProcessingDuration())) {
            selected.apply(this,false);
            progress=0;
            dirty=true;
        }
    }
    private void selectRecipe() {
        selected=null;blocked=false;
        ResourceLocation next=null;
        if(!activeFilter.getStackInSlot(0).isEmpty() || !input.isEmpty() || hasItems()) {
            for(var r:manager.getAllRecipesFor(CbcGcRecipeTypes.FILTERING)) {
                if(next!=null && r.id().compareTo(next)>=0)continue;
                switch(r.value().evaluate(this,true)) {
                    case READY -> { selected=r.value();next=r.id(); }
                    case BLOCKED -> blocked=true;
                    default -> {}
                }
            }
        }
        if(selected!=null)blocked=false;
        if(next==null || !next.equals(activeRecipe)) { progress=0;setChanged(); }
        activeRecipe=next;
    }
    private boolean hasItems() {
        for(int i=0;i<inputItems.getSlots();i++)if(!inputItems.getStackInSlot(i).isEmpty())return true;
        return false;
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider lookup,boolean clientPacket) {
        super.write(tag,lookup,clientPacket);
        tag.put("FilterInput",input.writeToNBT(lookup,new CompoundTag()));
        tag.put("FilterOutput",output.writeToNBT(lookup,new CompoundTag()));
        tag.put("FilterItems",inputItems.serializeNBT(lookup));
        tag.put("FilterResults",outputItems.serializeNBT(lookup));
        tag.put("ActiveFilter",activeFilter.serializeNBT(lookup));
        tag.putDouble("FilterProgress",progress);
        if(clientPacket)tag.putBoolean("FilterBlocked",blocked);
        if(activeRecipe!=null)tag.putString("FilterRecipe",activeRecipe.toString());
    }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider lookup,boolean clientPacket) {
        super.read(tag,lookup,clientPacket);
        input.readFromNBT(lookup,tag.getCompound("FilterInput"));
        output.readFromNBT(lookup,tag.getCompound("FilterOutput"));
        inputItems.deserializeNBT(lookup,tag.getCompound("FilterItems"));
        outputItems.deserializeNBT(lookup,tag.getCompound("FilterResults"));
        activeFilter.deserializeNBT(lookup,tag.getCompound("ActiveFilter"));
        progress=Math.max(0,tag.getDouble("FilterProgress"));
        activeRecipe=ResourceLocation.tryParse(tag.getString("FilterRecipe"));
        blocked=tag.getBoolean("FilterBlocked");
        dirty=true;
    }
}
