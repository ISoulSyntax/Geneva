package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.mcreator.cbcgc.item.CbcGcTreatmentItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

public final class CbcGcBioItemClient {
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(()->{
            if(net.neoforged.fml.ModList.get().isLoaded("curios"))CbcGcMedicalMaskRenderer.register();
            ItemProperties.register(CbcGcModItems.RAPID_TEST.get(),ResourceLocation.fromNamespaceAndPath("cbc_gc","assay"),
                    (stack,level,entity,seed)->{
                        var tag=net.mcreator.cbcgc.item.CbcGcRapidTestItem.data(stack);
                        if(tag.contains("Result"))return tag.getCompound("Result").getBoolean("Detected")?3:2;
                        return tag.hasUUID("Target")?1:0;
                    });
            for(var entry:CbcGcModItems.PHARMACY.values())
                if(entry.get() instanceof CbcGcTreatmentItem item && !item.looseTablet())
                ItemProperties.register(item,
                        ResourceLocation.fromNamespaceAndPath("cbc_gc","used_tablets"),
                        (stack,level,entity,seed)->CbcGcTreatmentItem.CAPACITY-CbcGcTreatmentItem.remaining(stack));
        });
        event.enqueueWork(() -> ItemProperties.register(CbcGcModItems.PATHOGEN_MODULE.get(),
                ResourceLocation.fromNamespaceAndPath("cbc_gc","module_icon"), (stack,level,entity,seed) -> {
                    var data = CbcGcModuleItem.data(stack);
                    if(data!=null)return CbcGcPathogenModules.indexOf(data.moduleId())+1;
                    var icon=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
                    return icon==null?0:icon.value();
                }));
    }
    private CbcGcBioItemClient() { }
}
