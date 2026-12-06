package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcTestTubeItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Маска содержимого тонируется реальным цветом жидкости, стекло остаётся светлым.
 * У воды цвет приходит из tint, а у многих модовых жидкостей уже запечён в PNG.
 * Поэтому умножаем средний цвет первого кадра still-спрайта на динамический tint;
 * одного getTintColor недостаточно: хлор/масло иначе были бы белыми.
 */
public final class CbcGcTestTubeClient {
    private static final Map<ResourceLocation,Integer> SPRITE_COLORS = new ConcurrentHashMap<>();

    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(()->ItemProperties.register(CbcGcModItems.TEST_TUBE.get(),
                ResourceLocation.fromNamespaceAndPath("cbc_gc","filled"),
                  (stack,level,entity,seed)->net.mcreator.cbcgc.bio.CbcGcTubePathogens.filled(stack)?1:0));
    }

    public static void registerColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack,layer)->layer == 0 ? liquidColor(stack) : -1,CbcGcModItems.TEST_TUBE.get());
    }

    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)
                manager->SPRITE_COLORS.clear());
    }

    public static int liquidColor(ItemStack stack) {
        var blood=net.mcreator.cbcgc.bio.CbcGcTubePathogens.blood(stack);if(blood!=null)return 0xFF000000 | blood.rgb();
        if (net.mcreator.cbcgc.bio.CbcGcTubePathogens.sample(stack)) return 0xFF85D94B;
        var fluid=CbcGcTestTubeItem.fluid(stack);
        if (fluid.isEmpty()) return -1;
        var client=IClientFluidTypeExtensions.of(fluid.getFluid());
        ResourceLocation texture=client.getStillTexture(fluid);
        int base=texture == null ? 0xFFFFFF : SPRITE_COLORS.computeIfAbsent(texture,CbcGcTestTubeClient::average);
        int tint=client.getTintColor(fluid);
        int r=((base>>16)&255)*((tint>>16)&255)/255;
        int g=((base>>8)&255)*((tint>>8)&255)/255;
        int b=(base&255)*(tint&255)/255;
        // Чуть усиливаем отличия каналов, сохраняя оттенок. Прозрачность стекла
        // меняется в текстуре, здесь только контраст воды/реагента, не его тип.
        float gray=(r+g+b)/3F;
        r=Math.max(0,Math.min(255,Math.round(gray+(r-gray)*1.25F)));
        g=Math.max(0,Math.min(255,Math.round(gray+(g-gray)*1.25F)));
        b=Math.max(0,Math.min(255,Math.round(gray+(b-gray)*1.25F)));
        return 0xFF000000 | r<<16 | g<<8 | b;
    }

    private static int average(ResourceLocation texture) {
        var sprite=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture).contents();
        var image=sprite.getOriginalImage();
        long r=0,g=0,b=0,weight=0;
        for(int y=0;y<sprite.height();y++) for(int x=0;x<sprite.width();x++) {
            int abgr=image.getPixelRGBA(x,y);
            int a=(abgr>>>24)&255;
            r+=(abgr&255)*a; g+=((abgr>>8)&255)*a; b+=((abgr>>16)&255)*a; weight+=a;
        }
        return weight==0 ? 0xFFFFFF : (int)(r/weight)<<16 | (int)(g/weight)<<8 | (int)(b/weight);
    }

    private CbcGcTestTubeClient() { }
}
