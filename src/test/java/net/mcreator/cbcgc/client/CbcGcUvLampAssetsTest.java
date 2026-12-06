package net.mcreator.cbcgc.client;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcUvLampAssetsTest {
    private JsonObject json(String path) throws java.io.IOException {
        try(var reader=new java.io.InputStreamReader(java.util.Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("assets/cbc_gc/"+path)),java.nio.charset.StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
    @Test void allMountingAndPowerStatesUseCompositeModelsWithDynamicChargedTube() throws java.io.IOException {
        var variants=json("blockstates/uv_lamp.json").getAsJsonObject("variants");assertEquals(24,variants.size());
        for(var face:new String[]{"floor","wall","ceiling"})for(var direction:new String[]{"north","east","south","west"})for(boolean lit:new boolean[]{false,true}) {
            var variant=variants.getAsJsonObject("face="+face+",facing="+direction+",lit="+lit);
            assertNotNull(variant);assertEquals("cbc_gc:block/uv_lamp_"+(lit?"on":"off"),variant.get("model").getAsString());
        }
        for(var name:new String[]{"on","off"})assertEquals("neoforge:composite",json("models/block/uv_lamp_"+name+".json").get("loader").getAsString());
        var charged=json("models/block/uv_lamp_on.json").getAsJsonObject("children");
        assertTrue(charged.has("housing"));assertFalse(charged.has("tube"));assertFalse(charged.has("halo"));
        assertEquals("cbc_gc:block/uv_lamp_off",json("models/item/uv_lamp.json").get("parent").getAsString());
    }
    @Test void onlyChargedTubeIsFullbrightNeverTheMetalHousing() throws java.io.IOException {
        var metal=json("models/block/uv_lamp_housing.json").getAsJsonArray("elements");assertTrue(metal.size()>8,"industrial fitting is multiple geometric parts");
        for(var element:metal)assertFalse(element.getAsJsonObject().has("neoforge_data"),"metal must retain world lighting");
        var tube=json("models/block/uv_lamp_tube_on.json").getAsJsonArray("elements");assertEquals(8,tube.size(),"eight faces of a slender cylinder, not a neon cube");
        for(var element:tube)assertEquals(15,element.getAsJsonObject().getAsJsonObject("neoforge_data").get("block_light").getAsInt());
        for(var element:json("models/block/uv_lamp_tube_off.json").getAsJsonArray("elements"))assertFalse(element.getAsJsonObject().has("neoforge_data"));
        assertFalse(json("models/block/uv_lamp_off.json").getAsJsonObject("children").has("halo"));
    }
    @Test void tubeIsBrightLightBlueAndLowDetailWithoutHaloPlanes() throws java.io.IOException {
        var loader=getClass().getClassLoader();
        assertNull(loader.getResource("assets/cbc_gc/models/block/uv_lamp_halo.json"));
        var tube=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(loader.getResource("assets/cbc_gc/textures/block/uv_lamp_tube_on.png")));
        assertEquals(16,tube.getWidth());assertEquals(16,tube.getHeight());
        var emission=javax.imageio.ImageIO.read(java.util.Objects.requireNonNull(loader.getResource("assets/cbc_gc/textures/block/uv_lamp_tube_on_s.png")));
        assertEquals(16,emission.getWidth());assertEquals(254,emission.getRGB(0,0)>>>24,"LabPBR emissive companion map");
        for(int y=0;y<16;y++)for(int x=0;x<16;x++) {
            int rgb=tube.getRGB(x,y);assertEquals(255,rgb&255);assertTrue((rgb>>16&255)>=65 && (rgb>>8&255)>=165);
            assertEquals(tube.getRGB(0,0),rgb,"single flat texel avoids repeated stripes while retaining atlas-safe dimensions");
        }
        for(var element:json("models/block/uv_lamp_tube_on.json").getAsJsonArray("elements"))
            for(var face:element.getAsJsonObject().getAsJsonObject("faces").entrySet())assertEquals(0,face.getValue().getAsJsonObject().get("tintindex").getAsInt());
    }
    @Test void humHasMonoOggAssetAndSubtitle() throws java.io.IOException {
        var sound=json("sounds.json").getAsJsonObject("uv_lamp_hum");
        assertEquals("subtitles.cbc_gc.uv_lamp_hum",sound.get("subtitle").getAsString());
        try(var audio=getClass().getClassLoader().getResourceAsStream("assets/cbc_gc/sounds/uv_lamp_hum.ogg")) {
            assertNotNull(audio);assertArrayEquals(new byte[]{'O','g','g','S'},audio.readNBytes(4));
        }
    }
}
