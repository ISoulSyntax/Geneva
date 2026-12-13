package net.mcreator.cbcgc.create;

import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Собственный тип рецептов смешивания.
 *
 * <p>Create жёстко ограничивает рецепты {@code create:mixing} двумя жидкими ингредиентами
 * ({@code BasinRecipe#getMaxFluidInputCount()} возвращает литерал {@code 2}), а рецепт с третьей
 * жидкостью отбрасывается ещё на этапе загрузки мира. Обойти это без патча Create можно только
 * своим типом рецептов — у него свой сериализатор, а значит и своя проверка лимитов.
 *
 * <p>Этот тип выполняется блоком {@link AluminumMixerBlockEntity} в чаше
 * {@link AluminumBasinBlockEntity}.
 */
public final class CbcGcRecipeTypes {

    public static final String ALUMINUM_MIXING_ID = "aluminum_mixing";

    public static final ResourceLocation ALUMINUM_MIXING_RL =
            ResourceLocation.fromNamespaceAndPath("cbc_gc", ALUMINUM_MIXING_ID);

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZER_REGISTRY =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, "cbc_gc");

    public static final DeferredRegister<RecipeType<?>> TYPE_REGISTRY =
            DeferredRegister.create(Registries.RECIPE_TYPE, "cbc_gc");

    public static final ResourceLocation FILTERING_RL=ResourceLocation.fromNamespaceAndPath("cbc_gc","filtering");
    public static final RecipeType<CbcGcFilteringRecipe> FILTERING=new RecipeType<>() {
        @Override public String toString() { return FILTERING_RL.toString(); }
    };
    public static final DeferredHolder<RecipeSerializer<?>,StandardProcessingRecipe.Serializer<CbcGcFilteringRecipe>>
            FILTERING_SERIALIZER=SERIALIZER_REGISTRY.register("filtering",
            ()->new StandardProcessingRecipe.Serializer<>(CbcGcFilteringRecipe::new));
    public static final IRecipeTypeInfo FILTERING_INFO=new IRecipeTypeInfo() {
        @Override public ResourceLocation getId() { return FILTERING_RL; }
        @SuppressWarnings("unchecked")
        @Override public <T extends RecipeSerializer<?>> T getSerializer() { return (T)FILTERING_SERIALIZER.get(); }
        @SuppressWarnings("unchecked")
        @Override public <I extends RecipeInput,R extends Recipe<I>> RecipeType<R> getType() { return (RecipeType<R>)FILTERING; }
    };

    public static final DeferredHolder<RecipeSerializer<?>,net.mcreator.cbcgc.item.CbcGcTestTubeRecipe.Serializer>
            TEST_TUBES_SERIALIZER=SERIALIZER_REGISTRY.register("test_tubes",net.mcreator.cbcgc.item.CbcGcTestTubeRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>,net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<net.mcreator.cbcgc.item.CbcGcAttachMedicalReportRecipe>>
            ATTACH_MEDICAL_REPORT=SERIALIZER_REGISTRY.register("attach_medical_report",
                    ()->new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(net.mcreator.cbcgc.item.CbcGcAttachMedicalReportRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>,net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<net.mcreator.cbcgc.item.CbcGcThermometerReportRecipe>>
            THERMOMETER_REPORT=SERIALIZER_REGISTRY.register("thermometer_report",
                    ()->new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(net.mcreator.cbcgc.item.CbcGcThermometerReportRecipe::new));

    public static final RecipeType<AluminumMixingRecipe> ALUMINUM_MIXING = new RecipeType<>() {
        @Override
        public String toString() {
            return ALUMINUM_MIXING_RL.toString();
        }
    };

    public static final DeferredHolder<RecipeSerializer<?>, StandardProcessingRecipe.Serializer<AluminumMixingRecipe>>
            ALUMINUM_MIXING_SERIALIZER = SERIALIZER_REGISTRY.register(ALUMINUM_MIXING_ID,
            () -> new StandardProcessingRecipe.Serializer<>(AluminumMixingRecipe::new));

    public static final IRecipeTypeInfo ALUMINUM_MIXING_INFO = new IRecipeTypeInfo() {
        @Override
        public ResourceLocation getId() {
            return ALUMINUM_MIXING_RL;
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) ALUMINUM_MIXING_SERIALIZER.get();
        }

        @SuppressWarnings("unchecked")
        @Override
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) ALUMINUM_MIXING;
        }
    };

    // ---------------------------------------------------------------------------------
    // Закалка обдувом хлором (этап 3 цепочки бронепластины).
    // ---------------------------------------------------------------------------------

    public static final String CHLORINE_QUENCHING_ID = "chlorine_quenching";

    public static final ResourceLocation CHLORINE_QUENCHING_RL =
            ResourceLocation.fromNamespaceAndPath("cbc_gc", CHLORINE_QUENCHING_ID);

    public static final RecipeType<CbcGcChlorineQuenchingRecipe> CHLORINE_QUENCHING = new RecipeType<>() {
        @Override
        public String toString() {
            return CHLORINE_QUENCHING_RL.toString();
        }
    };

    public static final DeferredHolder<RecipeSerializer<?>, StandardProcessingRecipe.Serializer<CbcGcChlorineQuenchingRecipe>>
            CHLORINE_QUENCHING_SERIALIZER = SERIALIZER_REGISTRY.register(CHLORINE_QUENCHING_ID,
            () -> new StandardProcessingRecipe.Serializer<>(CbcGcChlorineQuenchingRecipe::new));

    public static final IRecipeTypeInfo CHLORINE_QUENCHING_INFO = new IRecipeTypeInfo() {
        @Override
        public ResourceLocation getId() {
            return CHLORINE_QUENCHING_RL;
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) CHLORINE_QUENCHING_SERIALIZER.get();
        }

        @SuppressWarnings("unchecked")
        @Override
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) CHLORINE_QUENCHING;
        }
    };

    private CbcGcRecipeTypes() {
    }
}
