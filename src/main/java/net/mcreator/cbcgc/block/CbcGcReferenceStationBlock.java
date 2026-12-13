package net.mcreator.cbcgc.block;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import net.mcreator.cbcgc.block.entity.CbcGcLabBlockEntity;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

public final class CbcGcReferenceStationBlock extends KineticBlock implements EntityBlock {
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    private final java.util.function.Supplier<? extends BlockEntityType<? extends CbcGcLabBlockEntity>> factory;
    public CbcGcReferenceStationBlock(Properties properties){this(properties,()->CbcGcBlockEntities.REFERENCE_STATION.get());}
    public CbcGcReferenceStationBlock(Properties properties,java.util.function.Supplier<? extends BlockEntityType<? extends CbcGcLabBlockEntity>> factory){
        super(properties);this.factory=factory;
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());}
    @Override public Direction.Axis getRotationAxis(BlockState state){return state.getValue(FACING).getAxis();}
    @Override public boolean hasShaftTowards(LevelReader level,BlockPos pos,BlockState state,Direction face){return face==state.getValue(FACING).getOpposite();}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return factory.get().create(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return type==factory.get()?(world,pos,block,be)->((CbcGcLabBlockEntity)be).tick():null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcLabBlockEntity be)
            player.openMenu(be,buf->buf.writeBlockPos(pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if(!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CbcGcLabBlockEntity be)
            Containers.dropContents(level,pos,be);
        super.onRemove(state,level,pos,next,moved);
    }
}
