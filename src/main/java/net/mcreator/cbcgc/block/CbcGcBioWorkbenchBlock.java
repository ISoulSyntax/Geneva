package net.mcreator.cbcgc.block;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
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

/** Лабораторный станок: один контроллер, задний привод Create и занимающие место части.
 * Биоверстак занимает 1×1×2.3 блока.
 * Части без инвентаря перенаправляют взаимодействие контроллеру: дублирования лута нет.
 */
public class CbcGcBioWorkbenchBlock extends KineticBlock implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public CbcGcBioWorkbenchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** Поворот готового многоблочного корпуса не должен оставлять старые части.
     * Направление выбирается при установке; для смены направления станок переставляют.
     */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) { return state; }

    @Override
    public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state) {
        return net.minecraft.world.level.material.PushReaction.BLOCK;
    }

    public java.util.List<BlockPos> occupied(BlockPos root) {
        return java.util.List.of(root.above(),root.above(2));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        for (BlockPos part : occupied(pos)) {
            if (context.getLevel().isOutsideBuildHeight(part)
                    || !context.getLevel().getBlockState(part).canBeReplaced()) return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level.isClientSide || old.is(state.getBlock())) return;
        for (BlockPos at : occupied(pos)) {
            // Прямые команды/структуры не должны затирать чужие блоки.
            if (level.getBlockState(at).canBeReplaced())
                level.setBlock(at, CbcGcModBlocks.BIO_WORKBENCH_PART.get().defaultBlockState()
                        .setValue(CbcGcBioWorkbenchPartBlock.OFFSET,
                                CbcGcBioWorkbenchPartBlock.verticalOffset(at.getY()-pos.getY())), 3);
        }
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(FACING).getAxis(); }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CbcGcBioWorkbenchBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == CbcGcBlockEntities.BIO_WORKBENCH.get()
                ? (world, pos, block, be) -> ((CbcGcBioWorkbenchBlockEntity) be).tick() : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CbcGcBioWorkbenchBlockEntity workbench)
            player.openMenu(workbench, buf -> buf.writeBlockPos(pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock())) {
            if (level.getBlockEntity(pos) instanceof CbcGcBioWorkbenchBlockEntity workbench)
                Containers.dropContents(level, pos, workbench);
            for (BlockPos at : occupied(pos)) {
                BlockState part = level.getBlockState(at);
                if (part.getBlock() instanceof CbcGcBioWorkbenchPartBlock
                        && CbcGcBioWorkbenchPartBlock.controller(at, part).equals(pos))
                    level.removeBlock(at, false);
            }
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
