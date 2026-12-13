package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.*;

/** A fixed 250 mB vessel, not a potion or medicine. */
public final class CbcGcFilteredWaterBottleItem extends Item {
    public CbcGcFilteredWaterBottleItem() { super(new Properties().stacksTo(16)); }
    public static IFluidHandlerItem handler(ItemStack stack) {
        return new IFluidHandlerItem() {
            private ItemStack container=stack;
            @Override public ItemStack getContainer() { return container; }
            private FluidStack contents() {
                return container.is(CbcGcModItems.FILTERED_WATER_BOTTLE.get())?new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),250):FluidStack.EMPTY;
            }
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int tank) { return contents(); }
            @Override public int getTankCapacity(int tank) { return 250; }
            @Override public boolean isFluidValid(int tank,FluidStack fluid) { return fluid.is(CbcGcModFluids.FILTERED_WATER.get()); }
            @Override public int fill(FluidStack fluid,FluidAction action) { return 0; }
            @Override public FluidStack drain(int amount,FluidAction action) {
                if(amount<250 || contents().isEmpty())return FluidStack.EMPTY;
                var result=contents();
                if(action.execute())container=new ItemStack(Items.GLASS_BOTTLE);
                return result;
            }
            @Override public FluidStack drain(FluidStack fluid,FluidAction action) {
                return fluid.is(CbcGcModFluids.FILTERED_WATER.get())?drain(fluid.getAmount(),action):FluidStack.EMPTY;
            }
        };
    }
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM,(stack,context)->handler(stack),CbcGcModItems.FILTERED_WATER_BOTTLE.get());
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        if(context.getPlayer()==null)return InteractionResult.PASS;
        var tank=context.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,context.getClickedPos(),context.getClickedFace());
        if(tank==null)return InteractionResult.PASS;
        if(context.getLevel().isClientSide)return InteractionResult.SUCCESS;
        return FluidUtil.interactWithFluidHandler(context.getPlayer(),context.getHand(),tank)?InteractionResult.SUCCESS:InteractionResult.PASS;
    }
}
