package net.mcreator.cbcgc.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Vanilla age/growth/bonemeal and Create harvester support, with natural planting soils. */
public final class CbcGcMaterialCropBlock extends CropBlock {
    private final Supplier<? extends ItemLike> seed;
    private final boolean desert;

    public CbcGcMaterialCropBlock(Properties properties, Supplier<? extends ItemLike> seed, boolean desert) {
        super(properties);
        this.seed=seed;
        this.desert=desert;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return seed.get();
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || (desert && (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)));
    }
}
