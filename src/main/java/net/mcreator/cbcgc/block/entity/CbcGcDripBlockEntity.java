package net.mcreator.cbcgc.block.entity;

import net.mcreator.cbcgc.block.CbcGcDripBlock;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** No idle ticker; the resting player's online organ clock requests a bounded interval. */
public final class CbcGcDripBlockEntity extends BlockEntity {
    private static final int CAPACITY=120*20;
    private int remaining;
    public CbcGcDripBlockEntity(BlockPos pos,BlockState state) { super(CbcGcBlockEntities.IV_DRIP.get(),pos,state); }
    @Override public void onLoad() {
        super.onLoad();
        // Older stands saved only the fill property. Orient them once, preserving the exact charge.
        if(level!=null && !level.isClientSide && getBlockState().canSurvive(level,worldPosition)) {
            var facing=CbcGcDripBlock.FACING;
            var aligned=getBlockState().setValue(facing,level.getBlockState(worldPosition.below()).getValue(facing));
            if(aligned!=getBlockState())level.setBlock(worldPosition,aligned,2);
        }
    }
    public int remainingTicks() { return remaining; }
    public boolean refill() {
        if(level==null || level.isClientSide || remaining!=0)return false;
        remaining=CAPACITY;
        update();
        return true;
    }
    public boolean supply(int ticks) {
        if(level==null || level.isClientSide || remaining==0 || ticks<1 || ticks>20)return false;
        remaining=Math.max(0,remaining-ticks);
        update();
        return true;
    }
    private void update() {
        setChanged();
        int fill=(remaining*4+CAPACITY-1)/CAPACITY;
        var state=getBlockState();
        if(state.getValue(CbcGcDripBlock.FILL)!=fill)
            level.setBlock(worldPosition,state.setValue(CbcGcDripBlock.FILL,fill),2);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        tag.putInt("Remaining",remaining);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        remaining=Math.clamp(tag.getInt("Remaining"),0,CAPACITY);
    }
}
