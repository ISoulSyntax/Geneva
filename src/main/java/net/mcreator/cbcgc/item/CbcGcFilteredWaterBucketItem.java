package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Tank transfers keep the fluid ID; releasing the bucket into the world gives vanilla water. */
public final class CbcGcFilteredWaterBucketItem extends BucketItem {
    public CbcGcFilteredWaterBucketItem() {
        super(CbcGcModFluids.FILTERED_WATER.get(),new Properties().craftRemainder(Items.BUCKET).stacksTo(1));
    }
    @Override public boolean emptyContents(Player player,Level level,BlockPos pos,BlockHitResult hit) {
        return ((BucketItem)Items.WATER_BUCKET).emptyContents(player,level,pos,hit);
    }
}
