package net.mcreator.cbcgc.block;

import net.mcreator.cbcgc.block.entity.CbcGcDripBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Clamps directly to the couch head so a bag can never feed two adjacent seats. */
public final class CbcGcDripBlock extends Block implements EntityBlock {
    public static final IntegerProperty FILL=IntegerProperty.create("fill",0,4);
    public static final DirectionProperty FACING=CbcGcCouchBlock.FACING;
    public CbcGcDripBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FILL,0).setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FILL,FACING); }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        var below=level.getBlockState(pos.below());
        return below.getBlock() instanceof CbcGcCouchBlock && below.getValue(CbcGcCouchBlock.HEAD);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos=context.getClickedPos();
        return canSurvive(defaultBlockState(),context.getLevel(),pos)
                ?defaultBlockState().setValue(FACING,context.getLevel().getBlockState(pos.below()).getValue(FACING)):null;
    }
    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState other,LevelAccessor level,BlockPos pos,BlockPos neighbor) {
        if(side!=Direction.DOWN)return state;
        return canSurvive(state,level,pos)?state.setValue(FACING,other.getValue(FACING)):Blocks.AIR.defaultBlockState();
    }
    @Override protected BlockState rotate(BlockState state,Rotation rotation) {
        return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState state,Mirror mirror) {
        return rotate(state,mirror.getRotation(state.getValue(FACING)));
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return switch(state.getValue(FACING)) {
            case NORTH -> box(0,0,6,3,15,16);
            case EAST -> box(0,0,0,10,15,3);
            case SOUTH -> box(13,0,0,16,15,10);
            case WEST -> box(6,0,13,16,15,16);
            default -> throw new IllegalStateException("Vertical couch");
        };
    }
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        // The soft bag must not block placement next to a patient already lying on the couch.
        return Shapes.empty();
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new CbcGcDripBlockEntity(pos,state); }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                        Player player,InteractionHand hand,BlockHitResult hit) {
        if(!stack.is(CbcGcModItems.SALINE_BAG))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(player.isSpectator() || state.getValue(FILL)>0)return ItemInteractionResult.FAIL;
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcDripBlockEntity drip && drip.refill())
            stack.consume(1,player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
