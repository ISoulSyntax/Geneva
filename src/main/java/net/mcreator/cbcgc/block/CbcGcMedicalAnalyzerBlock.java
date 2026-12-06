package net.mcreator.cbcgc.block;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import net.mcreator.cbcgc.block.entity.CbcGcMedicalAnalyzerBlockEntity;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Separate diagnostic machine; the existing animal analyzer remains unchanged. */
public final class CbcGcMedicalAnalyzerBlock extends KineticBlock implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public CbcGcMedicalAnalyzerBlock(Properties properties) {
        super(properties); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite()); }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(FACING).getAxis(); }
    @Override public boolean hasShaftTowards(LevelReader level,BlockPos pos,BlockState state,Direction face) { return face==state.getValue(FACING).getOpposite(); }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new CbcGcMedicalAnalyzerBlockEntity(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return type==CbcGcBlockEntities.MEDICAL_ANALYZER.get() ? (world,pos,block,be)->((CbcGcMedicalAnalyzerBlockEntity)be).tick() : null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcMedicalAnalyzerBlockEntity be)
            player.openMenu(be,buf->buf.writeBlockPos(pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if(!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CbcGcMedicalAnalyzerBlockEntity be)
            Containers.dropContents(level,pos,be);
        super.onRemove(state,level,pos,next,moved);
    }
}
