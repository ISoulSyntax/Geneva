package net.mcreator.cbcgc.fluid;

import net.mcreator.cbcgc.bio.CbcGcBioSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** Shared chemical lookup in world space and loaded physical objects; never loads distant plots. */
public final class CbcGcFluidSpace {
    public static java.util.List<BlockPos> positions(Level level,Vec3 point){return CbcGcBioSpace.waterPositions(level,point);}
    public static BlockPos feetInFrame(LivingEntity entity,BlockPos frame){return BlockPos.containing(CbcGcBioSpace.inFrame(entity.level(),entity.position(),frame));}
    public static FluidState travelFluid(LivingEntity entity,FluidState original) {
        if(!CbcGcBioSpace.physics() || !original.isEmpty())return original;
        for(var pos:positions(entity.level(),entity.position())) {
            if(!entity.level().hasChunkAt(pos))continue;
            var state=entity.level().getFluidState(pos);
            if(state.getFluidType() instanceof net.mcreator.cbcgc.fluid.types.CbcGcFluidType && entity.isInFluidType(state))return state;
        }
        return original;
    }
    public static LevelChunk loadedChunk(ServerLevel level,int x,int z) {
        var chunk=level.getChunkSource().getChunkNow(x,z);
        return chunk!=null || !CbcGcBioSpace.physics()?chunk:net.mcreator.cbcgc.compat.CbcGcSableChemicalCompat.loadedChunk(level,x,z);
    }
    public static java.util.Set<Long> plotChunks(ServerLevel level,java.util.List<ServerPlayer> players,int radius) {
        return CbcGcBioSpace.physics()?net.mcreator.cbcgc.compat.CbcGcSableChemicalCompat.plotChunks(level,players,radius):java.util.Set.of();
    }
    private CbcGcFluidSpace() { }
}
