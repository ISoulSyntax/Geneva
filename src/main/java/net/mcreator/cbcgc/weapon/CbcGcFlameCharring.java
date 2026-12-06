package net.mcreator.cbcgc.weapon;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.*;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcFlameCharring {
    private record Heat(BlockState state,long last,int ticks) { }
    private static final Map<ServerLevel,Map<BlockPos,Heat>> HEAT=new IdentityHashMap<>();
    public static BlockState result(BlockState state) {
        // No machines, inventories, modded woods, nether fungi or arbitrary stone replacement.
        if(state.hasBlockEntity() || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("minecraft")) return null;
        if(state.is(BlockTags.LOGS_THAT_BURN) && state.hasProperty(RotatedPillarBlock.AXIS))
            return CbcGcModBlocks.CHARRED_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS,state.getValue(RotatedPillarBlock.AXIS));
        if(state.is(BlockTags.PLANKS)) {
            var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if(!id.equals("crimson_planks") && !id.equals("warped_planks")) return CbcGcModBlocks.CHARRED_PLANKS.get().defaultBlockState();
        }
        return null;
    }
    public static boolean contact(Player player,ItemStack weapon,BlockHitResult hit) {
        if(!(player.level() instanceof ServerLevel level) || hit.getType()!=HitResult.Type.BLOCK
                || !CbcGcFlamethrowerConfig.charBlocks() || !level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return false;
        BlockPos pos=hit.getBlockPos();
        if(!level.mayInteract(player,pos) || !player.mayUseItemAt(pos,hit.getDirection(),weapon)) return false;
        BlockState state=level.getBlockState(pos), replacement=result(state);
        if(replacement==null) return false;
        long now=level.getGameTime();
        var map=HEAT.computeIfAbsent(level,k->new LinkedHashMap<>());
        map.entrySet().removeIf(e->now-e.getValue().last>40);
        Heat previous=map.get(pos);
        if(previous!=null && previous.last==now && previous.state.equals(state)) return false;
        int ticks=previous!=null && previous.state.equals(state) ? previous.ticks+1 : 1;
        if(map.size()>=2048 && !map.containsKey(pos)) map.remove(map.keySet().iterator().next());
        map.put(pos.immutable(),new Heat(state,now,ticks));
        if(ticks<CbcGcFlamethrowerConfig.charContactTicks()) return false;
        map.remove(pos);
        if(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,state,player)).isCanceled()) return false;
        var snapshot=BlockSnapshot.create(level.dimension(),level,pos);
        level.setBlock(pos,replacement,3);
        if(EventHooks.onBlockPlace(player,snapshot,hit.getDirection())) { snapshot.restore(); return false; }
        var at=hit.getLocation().add(net.minecraft.world.phys.Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.04));
        level.sendParticles(ParticleTypes.SMOKE,at.x,at.y,at.z,6,.18,.18,.18,.025);
        return true;
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { HEAT.remove(event.getLevel()); }
    private CbcGcFlameCharring() { }
}
