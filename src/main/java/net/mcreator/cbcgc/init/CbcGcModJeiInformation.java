package net.mcreator.cbcgc.init;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Подсказки JEI о способах получения веществ, которые нельзя увидеть в рецептах.
 *
 * <p>Здесь показывается только то, чего нет в списке рецептов: в моде нет ни одного рецепта
 * добычи мочи — она получается доением коров в ведро, и без подсказки игрок ищет несуществующий
 * крафт.
 */
@JeiPlugin
public class CbcGcModJeiInformation implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("cbc_gc", "information");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        // All modules share one Item. Without this, JEI mixes their unrelated crafting recipes.
        registration.registerSubtypeInterpreter(CbcGcModItems.PATHOGEN_MODULE.get(), new ISubtypeInterpreter<ItemStack>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) {
                String key = CbcGcModuleItem.variantKey(stack);
                return key.isEmpty() ? null : key;
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                return CbcGcModuleItem.variantKey(stack);
            }
        });
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addIngredientInfo(
            List.of(new ItemStack(CbcGcModItems.URINE_BUCKET.get())),
            VanillaTypes.ITEM_STACK,
            Component.translatable("jei.cbc_gc.urine_milking_info")
        );
    }
}
