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
 * Подсказки дополняют категории Create управлением и особенностями предметов.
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
        registration.addIngredientInfo(List.of(new ItemStack(CbcGcModItems.MEDICAL_COUCH.get()),
                        new ItemStack(CbcGcModItems.IV_DRIP.get()),new ItemStack(CbcGcModItems.SALINE_BAG.get())),
                VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.recovery"));
        for(var medicine:net.mcreator.cbcgc.bio.CbcGcInjection.values()) {
            registration.addIngredientInfo(List.of(new ItemStack(CbcGcModItems.PHARMACY.get(medicine.id+"_ampoule").get()),
                            new ItemStack(CbcGcModItems.SYRINGE.get())),VanillaTypes.ITEM_STACK,
                    Component.translatable("treatment.cbc_gc.injection."+medicine.id),
                    Component.translatable("tooltip.cbc_gc.syringe.load_medicine"),
                    Component.translatable("tooltip.cbc_gc.syringe.inject_medicine"));
        }
        for(var aid:net.mcreator.cbcgc.bio.CbcGcTreatment.Aid.values()) {
            if(!CbcGcModItems.PHARMACY.containsKey(aid.id))continue;
            var forms=java.util.stream.Stream.of("","_tablet","_substance","_capsule","_capsule_blister")
                    .map(suffix->CbcGcModItems.PHARMACY.get(aid.id+suffix)).filter(java.util.Objects::nonNull)
                    .map(item->new ItemStack(item.get())).toList();
            registration.addIngredientInfo(forms,VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.medicine."+aid.id),
                    Component.translatable("jei.cbc_gc.medication_load"));
        }
        registration.addIngredientInfo(new ItemStack(CbcGcModItems.FILTER_BASIN.get()),
                VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.filter_controls"));
        registration.addIngredientInfo(List.of(new ItemStack(CbcGcModItems.AUTOCLAVE.get()),
                        new ItemStack(CbcGcModItems.PHARMA_REACTOR.get()),
                        new ItemStack(CbcGcModItems.TABLET_PRESS.get()),new ItemStack(CbcGcModItems.PHARMA_PACKER.get())),
                VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.pharma_controls"));
        registration.addIngredientInfo(new ItemStack(CbcGcModItems.LAB_JOURNAL.get()),
                VanillaTypes.ITEM_STACK,Component.translatable("screen.cbc_gc.journal.empty"));
        registration.addIngredientInfo(new ItemStack(CbcGcModItems.MEDICAL_CARD.get()),
                VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.medical_card"));
        registration.addIngredientInfo(new ItemStack(CbcGcModItems.FILTERED_BOTANICAL_BASE.get()),
                VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.filtered_base"));
        registration.addIngredientInfo(List.of(new ItemStack(CbcGcModItems.PURIFIED_SALT.get()),
                        new ItemStack(CbcGcModItems.PHARMACY.get("blister_stock").get()),
                        new ItemStack(CbcGcModItems.TABLET_BLEND.get()),
                        new ItemStack(CbcGcFoundationMaterials.item("dressing_blank")),
                        new ItemStack(CbcGcFoundationMaterials.item("packaged_botanical_base")),
                        new ItemStack(CbcGcModItems.STARCH.get()),new ItemStack(CbcGcModItems.CELLULOSE.get()),
                        new ItemStack(CbcGcModItems.GLUCOSE.get())),
                VanillaTypes.ITEM_STACK,Component.translatable("jei.cbc_gc.pharma_base"));
        registration.addIngredientInfo(
            List.of(new ItemStack(CbcGcModItems.URINE_BUCKET.get())),
            VanillaTypes.ITEM_STACK,
            Component.translatable("jei.cbc_gc.urine_milking_info")
        );
    }
}
