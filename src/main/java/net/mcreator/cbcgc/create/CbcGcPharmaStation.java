package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Separate Create processing types keep the operations out of ordinary mixing. */
public enum CbcGcPharmaStation implements IRecipeTypeInfo {
    AUTOCLAVE("autoclave","autoclaving",8),
    REACTOR("pharma_reactor","pharma_processing",12),
    PRESS("tablet_press","tablet_pressing",16),
    PACKER("pharma_packer","pharma_packing",4);

    public final String blockId;
    public final float stress;
    int inputSlots() { return this==PACKER?net.mcreator.cbcgc.item.CbcGcTreatmentItem.CAPACITY+1:4; }
    private final ResourceLocation id;
    final RecipeType<CbcGcPharmaRecipe> type=new RecipeType<>() {
        @Override public String toString() { return id.toString(); }
    };
    private final DeferredHolder<RecipeSerializer<?>,StandardProcessingRecipe.Serializer<CbcGcPharmaRecipe>> serializer;

    CbcGcPharmaStation(String blockId,String operation,float stress) {
        this.blockId=blockId;
        this.stress=stress;
        id=ResourceLocation.fromNamespaceAndPath("cbc_gc",operation);
        CbcGcRecipeTypes.TYPE_REGISTRY.register(operation,()->type);
        serializer=CbcGcRecipeTypes.SERIALIZER_REGISTRY.register(operation,
                ()->new StandardProcessingRecipe.Serializer<>(params->new CbcGcPharmaRecipe(this,params)));
    }
    @Override public ResourceLocation getId() { return id; }
    @Override @SuppressWarnings("unchecked")
    public <T extends RecipeSerializer<?>> T getSerializer() { return (T)serializer.get(); }
    @Override @SuppressWarnings("unchecked")
    public <I extends RecipeInput,R extends Recipe<I>> RecipeType<R> getType() { return (RecipeType<R>)type; }
}
