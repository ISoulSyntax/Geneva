package net.mcreator.cbcgc.fluid.types;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.function.Consumer;

public class HydrogenPeroxideFluidType
extends CbcGcFluidType {
    public HydrogenPeroxideFluidType() {
        super(FluidType.Properties.create().fallDistanceModifier(0.0f).canExtinguish(false).supportsBoating(true).canHydrate(true).motionScale(0.007).sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY).sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH));
    }

    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions(){
            private static final ResourceLocation STILL_TEXTURE = ResourceLocation.parse("cbc_gc:block/hydrogen_peroxide_still");
            private static final ResourceLocation FLOWING_TEXTURE = ResourceLocation.parse("cbc_gc:block/hydrogen_peroxide_still");

            public ResourceLocation getStillTexture() {
                return STILL_TEXTURE;
            }

            public ResourceLocation getFlowingTexture() {
                return FLOWING_TEXTURE;
            }
        });
    }
}
