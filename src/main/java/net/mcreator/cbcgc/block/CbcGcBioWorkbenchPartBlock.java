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
@net.neoforged.fml.common.EventBusSubscriber(modid="cbc_gc")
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
    static int verticalOffset(int height) {
        return 2*15 + height*5 + 2;
    }
    // Keep the original palette readable. Only the two cells directly above the
    // controller belong to the remaining model, regardless of its facing.
    private static boolean obsolete(BlockState state) {
        if (!(state.getBlock() instanceof CbcGcBioWorkbenchPartBlock)) return false;
        int offset=state.getValue(OFFSET);
        return offset!=verticalOffset(1) && offset!=verticalOffset(2);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onChunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (event.isNewChunk() || !(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        // Palette-filtered scan, also handles a side strip in a different chunk.
        // Defer edits until the chunk is ticking; never request its neighbours here.
        var chunk=event.getChunk();
        chunk.findBlocks(CbcGcBioWorkbenchPartBlock::obsolete,
                (pos,state)->chunk.getBlockTicks().schedule(new net.minecraft.world.ticks.ScheduledTick<>(
                        state.getBlock(),pos.immutable(),level.getGameTime()+1,level.nextSubTickCount())));
    }
    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level,
                        BlockPos pos, net.minecraft.util.RandomSource random) {
        if(obsolete(state))level.removeBlock(pos,false);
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
        if (!state.is(next.getBlock()) && !level.isClientSide && !obsolete(state)) {
            BlockPos root = controller(pos, state);
            if (level.getBlockState(root).getBlock() instanceof CbcGcBioWorkbenchBlock)
                level.destroyBlock(root, true);
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
