package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.mcreator.cbcgc.init.*;

/** One-block bowl with an open top and a single rear kinetic socket. */
public final class CbcGcFilterBasinBlock extends HorizontalKineticBlock implements IBE<CbcGcFilterBasinBlockEntity> {
    private static final VoxelShape SHAPE=Shapes.or(
            box(0,0,0,16,2,16),box(0,2,0,2,16,16),box(14,2,0,16,16,16),
            box(2,2,0,14,16,2),box(2,2,14,14,16,16));
    public CbcGcFilterBasinBlock(Properties properties) { super(properties); }
    @Override public Class<CbcGcFilterBasinBlockEntity> getBlockEntityClass() { return CbcGcFilterBasinBlockEntity.class; }
    @Override public BlockEntityType<? extends CbcGcFilterBasinBlockEntity> getBlockEntityType() {
        return CbcGcBlockEntities.FILTER_BASIN.get();
    }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(HORIZONTAL_FACING).getAxis(); }
    @Override public boolean hasShaftTowards(LevelReader level,BlockPos pos,BlockState state,Direction face) {
        return face==CbcGcRearDrive.side(state);
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) { return SHAPE; }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                       Player player,InteractionHand hand,BlockHitResult hit) {
        if(!(level.getBlockEntity(pos) instanceof CbcGcFilterBasinBlockEntity basin))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(stack.is(Items.GLASS_BOTTLE)) {
            var sample=new FluidStack(CbcGcModFluids.FILTERED_WATER.get(),250);
            if(basin.output.drain(sample,FluidAction.SIMULATE).getAmount()!=250)return ItemInteractionResult.FAIL;
            if(!level.isClientSide) {
                basin.output.drain(sample,FluidAction.EXECUTE);
                player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(CbcGcModItems.FILTERED_WATER_BOTTLE.get())));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if(stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM)!=null) {
            if(level.isClientSide)return ItemInteractionResult.SUCCESS;
            return FluidUtil.interactWithFluidHandler(player,hand,basin.fluidHandler())
                    ? ItemInteractionResult.SUCCESS:ItemInteractionResult.FAIL;
        }
        if(!basin.inputItems.isItemValid(0,stack))return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        ItemStack remaining=net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(basin.inputItems,stack.copy(),level.isClientSide);
        if(remaining.getCount()==stack.getCount())return ItemInteractionResult.FAIL;
        if(!level.isClientSide && !player.isCreative())player.setItemInHand(hand,remaining);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
                                                         Player player,BlockHitResult hit) {
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcFilterBasinBlockEntity basin) {
            if(player.isShiftKeyDown() && !basin.activeFilter.getStackInSlot(0).isEmpty()) {
                var filter=basin.activeFilter.extractItem(0,1,false);
                if(!player.getInventory().add(filter))player.drop(filter,false);
                return InteractionResult.SUCCESS;
            }
            var inventory=player.isShiftKeyDown()?basin.inputItems:basin.outputItems;
            for(int i=0;i<inventory.getSlots();i++) {
                var stack=inventory.extractItem(i,64,false);
                if(!stack.isEmpty()) {
                    if(!player.getInventory().add(stack))player.drop(stack,false);
                    break;
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CbcGcFilterBasinBlockEntity basin) {
            if(!level.isClientSide)
                for(var inv:java.util.List.of(basin.inputItems,basin.outputItems,basin.activeFilter))
                    for(int i=0;i<inv.getSlots();i++)popResource(level,pos,inv.getStackInSlot(i));
        }
        super.onRemove(state,level,pos,next,moving);
    }
}
