package net.mcreator.cbcgc.fluid.types;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;

public final class FilteredWaterFluidType extends CbcGcFluidType {
    public FilteredWaterFluidType() {
        super(FluidType.Properties.create().canExtinguish(true).canHydrate(true).supportsBoating(true)
                .sound(SoundActions.BUCKET_FILL,SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY,SoundEvents.BUCKET_EMPTY));
    }
    @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return ResourceLocation.parse("cbc_gc:block/filtered_water_still"); }
            @Override public ResourceLocation getFlowingTexture() { return ResourceLocation.parse("cbc_gc:block/filtered_water_flow"); }
        });
    }
}
