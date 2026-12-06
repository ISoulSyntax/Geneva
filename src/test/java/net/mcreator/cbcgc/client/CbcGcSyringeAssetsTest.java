package net.mcreator.cbcgc.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcSyringeAssetsTest {
    private JsonObject model(String name) throws java.io.IOException {
        var resource=getClass().getClassLoader().getResourceAsStream("assets/cbc_gc/models/item/"+name+".json");
        try(var reader=new java.io.InputStreamReader(java.util.Objects.requireNonNull(resource),java.nio.charset.StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
    @Test void glassAndContentsUseStableUnsortedItemLayers() throws java.io.IOException {
        for(var name:new String[]{"syringe","syringe_filled"}) {
            var model=model(name);
            assertEquals("neoforge:item_layers",model.get("loader").getAsString(),"default item-layer loader preserves submission order instead of sorting coplanar glass/content faces");
            assertFalse(model.has("render_types"),"do not replace default unsorted transparency with a sorted render type");
            assertEquals("minecraft:item/generated",model.get("parent").getAsString());
            assertEquals("cbc_gc:item/syringe",model.getAsJsonObject("textures").get("layer0").getAsString());
        }
        assertEquals("cbc_gc:item/syringe_blood",model("syringe_filled").getAsJsonObject("textures").get("layer1").getAsString());
        assertEquals("cbc_gc:item/syringe_filled",model("syringe").getAsJsonArray("overrides").get(0).getAsJsonObject().get("model").getAsString());
    }
    @Test void lowerGreyPixelsAreRemovedWithoutErasingWhitePadOrTransparentGlass() throws java.io.IOException {
        var image=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(getClass().getClassLoader().getResource("assets/cbc_gc/textures/item/syringe.png")));
        assertEquals(32,image.getWidth());assertEquals(32,image.getHeight());
        for(int y=22;y<32;y++)for(int x=0;x<32;x++) {
            int pixel=image.getRGB(x,y);
            assertFalse(pixel==0xFF3C4E54 || pixel==0xFF445A62 || pixel==0xFF667C87 || pixel==0xFFBECED2,"lower grey plunger pixels must stay removed");
        }
        assertEquals(0,image.getRGB(7,30));
        assertEquals(0,image.getRGB(8,24));
        assertEquals(0xFFDCE1D7,image.getRGB(3,25),"white plunger pad retained");
        assertEquals(0x69A8DDE5,image.getRGB(12,22),"partial-alpha glass retained, not turned into an opaque cutout");
    }
}
