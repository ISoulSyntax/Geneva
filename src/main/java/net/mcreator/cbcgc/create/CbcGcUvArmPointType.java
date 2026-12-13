package net.mcreator.cbcgc.create;

import com.simibubi.create.AllItems;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Like Create's respawn anchor: always selectable, deposit only, no buffer. */
public final class CbcGcUvArmPointType extends ArmInteractionPointType {
    public static void onRegister(RegisterEvent event) {
        event.register(CreateRegistries.ARM_INTERACTION_POINT_TYPE,
                ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,"uv_lamp"),CbcGcUvArmPointType::new);
    }

    @Override public boolean canCreatePoint(Level level,BlockPos pos,BlockState state) {
        return state.getBlock() instanceof CbcGcUvLampBlock;
    }

    @Override public ArmInteractionPoint createPoint(Level level,BlockPos pos,BlockState state) {
        return new AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint(this,level,pos,state) {
            @Override protected Direction getInteractionDirection() {
                return CbcGcUvLampBlock.outward(cachedState).getOpposite();
            }
            @Override protected Vec3 getInteractionPositionVector() {
                return CbcGcUvLampBlock.emitter(pos,cachedState);
            }
            @Override public ItemStack insert(ArmBlockEntity arm,ItemStack stack,boolean simulate) {
                if(!stack.is(AllItems.ELECTRON_TUBE.get()) || !level.isLoaded(pos)
                        || !(level.getBlockEntity(pos) instanceof CbcGcUvLampBlockEntity lamp))return stack;
                long now=System.currentTimeMillis();
                if(lamp.isRemoved() || lamp.active(now) || (!simulate && !lamp.charge(now)))return stack;
                return stack.copyWithCount(stack.getCount()-1);
            }
        };
    }
}
