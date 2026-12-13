package net.mcreator.cbcgc.fluid.types;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.SoundActions;

public final class PharmaFluidType extends CbcGcFluidType {
    private final String id;
    public PharmaFluidType(String id,int viscosity) {
        super(Properties.create().viscosity(viscosity)
                .sound(SoundActions.BUCKET_FILL,SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY,SoundEvents.BUCKET_EMPTY));
        this.id=id;
    }
    @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        var still=ResourceLocation.fromNamespaceAndPath("cbc_gc","block/"+id+"_still");
        var flow=ResourceLocation.fromNamespaceAndPath("cbc_gc","block/"+id+"_flow");
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return still; }
            @Override public ResourceLocation getFlowingTexture() { return flow; }
        });
    }
}
