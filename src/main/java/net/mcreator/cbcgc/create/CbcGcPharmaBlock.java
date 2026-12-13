package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.ItemHandlerHelper;

public final class CbcGcPharmaBlock extends HorizontalKineticBlock implements IBE<CbcGcPharmaBlockEntity> {
    final CbcGcPharmaStation station;
    public CbcGcPharmaBlock(Properties properties,CbcGcPharmaStation station) {
        super(properties);
        this.station=station;
    }
    @Override public Class<CbcGcPharmaBlockEntity> getBlockEntityClass() { return CbcGcPharmaBlockEntity.class; }
    @Override public BlockEntityType<? extends CbcGcPharmaBlockEntity> getBlockEntityType() {
        return CbcGcBlockEntities.PHARMA.get();
    }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(HORIZONTAL_FACING).getAxis(); }
    @Override public boolean hasShaftTowards(LevelReader level,BlockPos pos,BlockState state,Direction face) {
        return face==CbcGcRearDrive.side(state);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                       Player player,InteractionHand hand,BlockHitResult hit) {
        if(stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!(level.getBlockEntity(pos) instanceof CbcGcPharmaBlockEntity machine))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(machine.water()!=null && stack.getCapability(Capabilities.FluidHandler.ITEM)!=null) {
            if(level.isClientSide)return ItemInteractionResult.SUCCESS;
            return FluidUtil.interactWithFluidHandler(player,hand,machine.water())
                    ?ItemInteractionResult.SUCCESS:ItemInteractionResult.FAIL;
        }
        if(!machine.input.isItemValid(0,stack))return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(!level.isClientSide) {
            var rest=ItemHandlerHelper.insertItemStacked(machine.input,stack.copy(),false);
            if(rest.getCount()==stack.getCount())return ItemInteractionResult.FAIL;
            if(!player.isCreative())player.setItemInHand(hand,rest);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
                                                         Player player,BlockHitResult hit) {
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcPharmaBlockEntity machine) {
            var slots=player.isShiftKeyDown()?machine.input:machine.output;
            for(int i=0;i<slots.getSlots();i++) {
                var stack=slots.extractItem(i,64,false);
                if(stack.isEmpty())continue;
                if(!player.getInventory().add(stack))player.drop(stack,false);
                break;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcPharmaBlockEntity machine)
            for(int i=0;i<machine.items().getSlots();i++)popResource(level,pos,machine.items().getStackInSlot(i));
        super.onRemove(state,level,pos,next,moving);
    }
}
