package net.mcreator.cbcgc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Невидимая занимаемая часть станка. Смещение в blockstate переживает выгрузку чанка.
 * В верхнем слое коллизия ровно 0.3 блока, а не полный третий блок.
 */
public class CbcGcBioWorkbenchPartBlock extends Block {
    public static final IntegerProperty OFFSET = IntegerProperty.create("offset", 0, 74);
    public CbcGcBioWorkbenchPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OFFSET, 0));
    }
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(OFFSET); }
    public static BlockPos controller(BlockPos pos, BlockState state) {
        int n = state.getValue(OFFSET);
        return pos.offset(2 - n / 15, -(n % 15 / 5), 2 - n % 5);
    }
    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override
    public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state) {
        return net.minecraft.world.level.material.PushReaction.BLOCK;
    }
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Block.box(0, 0, 0, 16, state.getValue(OFFSET) % 15 / 5 == 2 ? 4.8 : 16, 16);
    }
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = controller(pos, state);
        BlockState base = level.getBlockState(root);
        if (base.getBlock() instanceof CbcGcBioWorkbenchBlock block)
            return block.useWithoutItem(base, level, root, player, hit);
        return InteractionResult.PASS;
    }
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && !level.isClientSide) {
            BlockPos root = controller(pos, state);
            if (level.getBlockState(root).getBlock() instanceof CbcGcBioWorkbenchBlock)
                level.destroyBlock(root, true);
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
