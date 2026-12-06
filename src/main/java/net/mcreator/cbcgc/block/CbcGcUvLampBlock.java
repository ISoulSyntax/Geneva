package net.mcreator.cbcgc.block;

import com.mojang.serialization.MapCodec;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

/** Static industrial fitting; only charge expiration is scheduled, never visual animation. */
public final class CbcGcUvLampBlock extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<CbcGcUvLampBlock> CODEC=simpleCodec(CbcGcUvLampBlock::new);
    public static final BooleanProperty LIT=BlockStateProperties.LIT;
    private static final Map<String,VoxelShape> SHAPES=new java.util.concurrent.ConcurrentHashMap<>();
    public CbcGcUvLampBlock(Properties properties) {
        super(properties);registerDefaultState(stateDefinition.any().setValue(FACE,AttachFace.FLOOR).setValue(FACING,Direction.NORTH).setValue(LIT,false));
    }
    @Override protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FACE,FACING,LIT); }
    public static Direction outward(BlockState state) {
        return switch(state.getValue(FACE)) {case FLOOR->Direction.UP;case CEILING->Direction.DOWN;case WALL->state.getValue(FACING);};
    }
    public static Vec3 emitter(BlockPos pos,BlockState state) { return Vec3.atCenterOf(pos).subtract(Vec3.atLowerCornerOf(outward(state).getNormal()).scale(.23)); }
    public static int yaw(BlockState state) { return switch(state.getValue(FACING)) {case EAST->90;case SOUTH->180;case WEST->270;default->0;}; }
    public static int pitch(BlockState state) { return switch(state.getValue(FACE)) {case WALL->90;case CEILING->180;default->0;}; }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        String key=state.getValue(FACE)+"/"+state.getValue(FACING);
        return SHAPES.computeIfAbsent(key,ignored->{
            VoxelShape result=Shapes.empty();
            for(var box:List.of(new AABB(0,0,5.5,16,.85,10.5),new AABB(0,.8,6.2,2.4,4,9.8),new AABB(13.6,.8,6.2,16,4,9.8),new AABB(2.4,2,7,13.6,3.6,9))) {
                Vec3 min=new Vec3(Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY),max=new Vec3(Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY);
                for(double x:new double[]{box.minX,box.maxX})for(double y:new double[]{box.minY,box.maxY})for(double z:new double[]{box.minZ,box.maxZ}) {
                    var p=new Vec3(x/16-.5,y/16-.5,z/16-.5).xRot((float)Math.toRadians(pitch(state))).yRot((float)-Math.toRadians(yaw(state))).add(.5,.5,.5);
                    min=new Vec3(Math.min(min.x,p.x),Math.min(min.y,p.y),Math.min(min.z,p.z));max=new Vec3(Math.max(max.x,p.x),Math.max(max.y,p.y),Math.max(max.z,p.z));
                }
                result=Shapes.or(result,Shapes.create(new AABB(min,max)));
            }return result.optimize();
        });
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        var normal=outward(state);var support=pos.relative(normal.getOpposite());return level.getBlockState(support).isFaceSturdy(level,support,normal);
    }
    @Override protected BlockState updateShape(BlockState state,Direction direction,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos neighborPos) {
        return direction==outward(state).getOpposite() && !canSurvive(state,level,pos)?Blocks.AIR.defaultBlockState():super.updateShape(state,direction,neighbor,level,pos,neighborPos);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new CbcGcUvLampBlockEntity(pos,state); }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if(!stack.is(com.simibubi.create.AllItems.ELECTRON_TUBE.get()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!level.isClientSide && !player.isSpectator() && level.getBlockEntity(pos) instanceof CbcGcUvLampBlockEntity lamp
                && lamp.charge(System.currentTimeMillis()))stack.shrink(1);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if(level.getBlockEntity(pos) instanceof CbcGcUvLampBlockEntity lamp)lamp.refreshCharge(System.currentTimeMillis());
    }
}
