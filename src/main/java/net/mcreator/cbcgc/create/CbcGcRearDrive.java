package net.mcreator.cbcgc.create;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** The unrotated shaft model is on SOUTH. Minecraft yaw and positive Y rotations have opposite signs. */
public final class CbcGcRearDrive {
    public static Direction side(BlockState state) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
    }
    public static float degrees(BlockState state) { return -side(state).toYRot(); }
    private CbcGcRearDrive() {}
}
