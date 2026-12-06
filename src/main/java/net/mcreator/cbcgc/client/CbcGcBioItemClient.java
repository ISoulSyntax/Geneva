package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

public final class CbcGcBioItemClient {
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(CbcGcModItems.PATHOGEN_MODULE.get(),
                ResourceLocation.fromNamespaceAndPath("cbc_gc","module_icon"), (stack,level,entity,seed) -> {
                    var data = CbcGcModuleItem.data(stack);
                    return data == null ? 0 : CbcGcPathogenModules.indexOf(data.moduleId())+1;
                }));
    }
    private CbcGcBioItemClient() { }
}
