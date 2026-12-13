package net.mcreator.cbcgc.block;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.entity.CbcGcDripBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;

/** The Create seat anchors the foot; the passenger lies with their eyes over the pillow. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcCouchBlock extends SeatBlock {
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HEAD=BooleanProperty.create("head");
    // Measured from the seam toward the pillow. The eyes sit slightly forward of the head centre.
    public static final double EYE_OFFSET=.54;
    public enum Care {
        NORMAL(1),REST(4),INFUSION(10);
        public final double multiplier;
        Care(double multiplier) { this.multiplier=multiplier; }
    }
    public CbcGcCouchBlock(Properties properties) {
        super(properties,DyeColor.CYAN);
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(HEAD,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING,HEAD);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var facing=context.getHorizontalDirection();
        var head=context.getClickedPos().relative(facing);
        var level=context.getLevel();
        if(!level.getWorldBorder().isWithinBounds(head) || !level.getBlockState(head).canBeReplaced(context)
                || !level.getFluidState(head).isEmpty())return null;
        return super.getStateForPlacement(context).setValue(FACING,facing).setValue(HEAD,false);
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack) {
        if(!level.isClientSide)level.setBlock(pos.relative(state.getValue(FACING)),
                state.setValue(HEAD,true).setValue(BlockStateProperties.WATERLOGGED,false),UPDATE_ALL);
    }
    private static Direction partner(BlockState state) {
        var facing=state.getValue(FACING);
        return state.getValue(HEAD)?facing.getOpposite():facing;
    }
    private static boolean matches(BlockState state,BlockState neighbor) {
        return neighbor.is(state.getBlock()) && neighbor.getValue(HEAD)!=state.getValue(HEAD)
                && neighbor.getValue(FACING)==state.getValue(FACING);
    }
    @Override public BlockState updateShape(BlockState state,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other) {
        if(side==partner(state) && !matches(state,neighbor))return Blocks.AIR.defaultBlockState();
        return super.updateShape(state,side,neighbor,level,pos,other);
    }
    @Override public BlockState playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player) {
        if(!level.isClientSide && player.isCreative() && state.getValue(HEAD)) {
            var other=pos.relative(partner(state));
            if(matches(state,level.getBlockState(other)))level.setBlock(other,level.getFluidState(other).createLegacyBlock(),UPDATE_ALL|UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level,pos,state,player);
    }
    @Override public BlockState rotate(BlockState state,Rotation rotation) {
        return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state,Mirror mirror) {
        return rotate(state,mirror.getRotation(state.getValue(FACING)));
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return box(0,0,0,16,state.getValue(HEAD)?9.5:8,16);
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return getShape(state,level,pos,ctx);
    }
    @Override public void updateEntityAfterFallOn(BlockGetter level,net.minecraft.world.entity.Entity entity) {
        // A landing must not bounce or automatically seat a mob on either half.
        entity.setDeltaMovement(entity.getDeltaMovement().multiply(1,0,1));
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                        Player player,InteractionHand hand,BlockHitResult hit) {
        if(!stack.isEmpty() || player.getOffhandItem().is(CbcGcModItems.IV_DRIP))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        var seat=state.getValue(HEAD)?pos.relative(partner(state)):pos;
        var aboveHead=seat.relative(state.getValue(FACING)).above();
        var overhead=level.getBlockState(aboveHead);
        if(player.isPassenger() || player.isSleeping() || player.isSpectator() || !player.isAlive()
                || !matches(state,level.getBlockState(pos.relative(partner(state))))
                || !level.getBlockState(seat.above()).getCollisionShape(level,seat.above()).isEmpty()
                || !(overhead.getBlock() instanceof CbcGcDripBlock) && !overhead.getCollisionShape(level,aboveHead).isEmpty()
                || isSeatOccupied(level,seat))return InteractionResult.FAIL;
        if(!level.isClientSide) {
            sitDown(level,seat,player);
            if(!(player.getVehicle() instanceof SeatEntity anchor))return InteractionResult.FAIL;
            // ServerPlayer.startRiding finishes with a teleport that rebuilds a square box.
            // Apply the same couch bounds as rideTick immediately after that sync.
            anchor.positionRider(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    public static Direction facing(LivingEntity patient) {
        if(!(patient instanceof Player) || !(patient.getVehicle() instanceof SeatEntity seat) || seat.isRemoved())return null;
        var level=patient.level();
        var pos=seat.blockPosition();
        var state=level.getBlockState(pos);
        if(!(state.getBlock() instanceof CbcGcCouchBlock) || state.getValue(HEAD))return null;
        var head=pos.relative(partner(state));
        return level.hasChunkAt(head) && matches(state,level.getBlockState(head))?state.getValue(FACING):null;
    }
    @SubscribeEvent public static void patientSize(EntityEvent.Size event) {
        if(event.getEntity() instanceof Player p && facing(p)!=null)
            event.setNewSize(EntityDimensions.scalable(.85F,.66F).withEyeHeight(.59F).scale(p.getScale()));
    }
    public record Rest(Care care,CbcGcDripBlockEntity stand) {
        private static final Rest NORMAL=new Rest(Care.NORMAL,null);
        public int remainingTicks() { return stand==null?0:stand.remainingTicks(); }
    }
    /** Read-only, including when the inspector is open. */
    public static Rest rest(ServerPlayer player) {
        var facing=facing(player);
        if(facing==null || player.isSpectator())return Rest.NORMAL;
        var pos=player.getVehicle().blockPosition().relative(facing).above();
        var drip=player.level().getBlockEntity(pos) instanceof CbcGcDripBlockEntity stand?stand:null;
        return new Rest(drip!=null && drip.remainingTicks()>0?Care.INFUSION:Care.REST,drip);
    }
    public static Care care(ServerPlayer player,int ticks) {
        var rest=rest(player);
        if(rest.care()==Care.INFUSION)rest.stand().supply(ticks);
        return rest.care();
    }
}
