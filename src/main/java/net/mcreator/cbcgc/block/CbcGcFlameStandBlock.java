package net.mcreator.cbcgc.block;

import net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

public final class CbcGcFlameStandBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE=Shapes.or(box(1,0,1,15,3,15),box(6,3,6,10,15,10));
    public CbcGcFlameStandBlock(Properties properties) {
        super(properties); registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING,context.getHorizontalDirection());
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) { return SHAPE; }
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state) { return net.minecraft.world.level.material.PushReaction.BLOCK; }
    @Override public BlockState rotate(BlockState state,Rotation rotation) { return state.setValue(FACING,rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state,Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new CbcGcFlameStandBlockEntity(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return !level.isClientSide && type==CbcGcBlockEntities.FLAME_STAND.get()
                ? (world,pos,block,be)->((CbcGcFlameStandBlockEntity)be).tick() : null;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if(!level.mayInteract(player,pos) || !player.mayUseItemAt(pos,hit.getDirection(),stack)) return ItemInteractionResult.FAIL;
        if(level.getBlockEntity(pos) instanceof CbcGcFlameStandBlockEntity stand) return stand.interact(player,hand);
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if(!level.mayInteract(player,pos) || !player.mayUseItemAt(pos,hit.getDirection(),player.getMainHandItem())) return InteractionResult.FAIL;
        if(level.getBlockEntity(pos) instanceof CbcGcFlameStandBlockEntity stand) {
            stand.interact(player,InteractionHand.MAIN_HAND);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if(!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcFlameStandBlockEntity stand) {
            ItemStack weapon=stand.removeWeapon();
            if(!weapon.isEmpty()) net.minecraft.world.Containers.dropItemStack(level,pos.getX()+.5,pos.getY()+.6,pos.getZ()+.5,weapon);
        }
        super.onRemove(state,level,pos,next,moved);
    }
}
