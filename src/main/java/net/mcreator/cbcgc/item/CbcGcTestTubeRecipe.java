package net.mcreator.cbcgc.item;

import com.mojang.serialization.MapCodec;
import net.mcreator.cbcgc.create.CbcGcRecipeTypes;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

/** A two-unit crafting batch remains two tubes, not a stackable equipment item. */
public final class CbcGcTestTubeRecipe extends ShapedRecipe {
    public CbcGcTestTubeRecipe(ShapedRecipePattern pattern) {
        super("",CraftingBookCategory.MISC,pattern,new ItemStack(CbcGcModItems.TEST_TUBE.get(),2));
    }
    @Override public RecipeSerializer<?> getSerializer() { return CbcGcRecipeTypes.TEST_TUBES_SERIALIZER.get(); }
    public static final class Serializer implements RecipeSerializer<CbcGcTestTubeRecipe> {
        private static final MapCodec<CbcGcTestTubeRecipe> CODEC=ShapedRecipePattern.MAP_CODEC.xmap(CbcGcTestTubeRecipe::new,recipe->recipe.pattern);
        private static final StreamCodec<RegistryFriendlyByteBuf,CbcGcTestTubeRecipe> STREAM=ShapedRecipePattern.STREAM_CODEC.map(CbcGcTestTubeRecipe::new,recipe->recipe.pattern);
        @Override public MapCodec<CbcGcTestTubeRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf,CbcGcTestTubeRecipe> streamCodec() { return STREAM; }
    }
}
