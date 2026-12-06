package net.mcreator.cbcgc.bio;

import java.util.Map;
import static java.util.Map.entry;

/** Fictional game sample colours, not real-world blood biology. One palette entry per vanilla mob type. */
public final class CbcGcBloodColors {
    private static final Map<String,Integer> VANILLA=Map.ofEntries(
            entry("allay",0x4AE5F5), entry("armadillo",0xB98275), entry("axolotl",0xF080AE),
            entry("bat",0x594339), entry("bee",0xEDB52C), entry("blaze",0xFFAD17),
            entry("bogged",0x718747), entry("breeze",0x82C8DC), entry("camel",0xCA8B4F),
            entry("cat",0xC79054), entry("cave_spider",0x245E84), entry("chicken",0xE5DFCC),
            entry("cod",0xAF8771), entry("cow",0x644236), entry("creeper",0x49FF24),
            entry("dolphin",0x719BBD), entry("donkey",0x81776A), entry("drowned",0x457B7F),
            entry("elder_guardian",0xB5C194), entry("ender_dragon",0x7924AB), entry("enderman",0x4D146D),
            entry("endermite",0x763D9E), entry("evoker",0x66776D), entry("fox",0xD76731),
            entry("frog",0xC19150), entry("ghast",0xD9E0E5), entry("giant",0x3C7B52),
            entry("glow_squid",0x29D6BB), entry("goat",0xD9D5C3), entry("guardian",0x3DA18C),
            entry("hoglin",0xBB7462), entry("horse",0x86552F), entry("husk",0xB99A46),
            entry("illusioner",0x566EAC), entry("iron_golem",0xABB6A7), entry("llama",0xC9AA87),
            entry("magma_cube",0xFF691B), entry("mooshroom",0xC4373F), entry("mule",0x70513C),
            entry("ocelot",0xDC9D36), entry("panda",0xB6C4BB), entry("parrot",0xE75B3E),
            entry("phantom",0x375692), entry("pig",0xF19AAA), entry("piglin",0xC58674),
            entry("piglin_brute",0xAE6753), entry("pillager",0x78858B), entry("player",0xBC2035),
            entry("polar_bear",0xE3E4D9), entry("pufferfish",0xE2C34D), entry("rabbit",0xB18A65),
            entry("ravager",0x656E69), entry("salmon",0xDC605A), entry("sheep",0xD8D4C9),
            entry("shulker",0xA86CBB), entry("silverfish",0x889D99), entry("skeleton",0xDDD1AF),
            entry("skeleton_horse",0xB8C29F), entry("slime",0x71E338), entry("sniffer",0x759646),
            entry("snow_golem",0xB7E2EC), entry("spider",0x762A42), entry("squid",0x293C69),
            entry("stray",0x9BC8D8), entry("strider",0xCA4057), entry("tadpole",0x746249),
            entry("trader_llama",0xBE9670), entry("tropical_fish",0xF0983A), entry("turtle",0x3FAD72),
            entry("vex",0x879FE5), entry("villager",0xB98E72), entry("vindicator",0x6D7D78),
            entry("wandering_trader",0xAC665E), entry("warden",0x0A7D81), entry("witch",0x943CB7),
            entry("wither",0x353A42), entry("wither_skeleton",0x555960), entry("wolf",0xA8ADB0),
            entry("zoglin",0x80935A), entry("zombie",0x638B3A), entry("zombie_horse",0x5B8854),
            entry("zombie_villager",0x7B904E), entry("zombified_piglin",0xA58F6B));
    public static boolean hasExplicit(String id) { return id.startsWith("minecraft:") && VANILLA.containsKey(id.substring(10)); }
    public static int color(String id) {
        if(hasExplicit(id)) return VANILLA.get(id.substring(10));
        // Stable across clients/restarts, namespace-aware, saturated enough to read inside glass.
        int hash=id.hashCode(), sector=Math.floorMod(hash,1536), step=sector%256;
        int high=208, low=48, ramp=low+(high-low)*step/255;
        int r,g,b;
        switch(sector/256) {
            case 0 -> { r=high; g=ramp; b=low; }
            case 1 -> { r=high-(ramp-low); g=high; b=low; }
            case 2 -> { r=low; g=high; b=ramp; }
            case 3 -> { r=low; g=high-(ramp-low); b=high; }
            case 4 -> { r=ramp; g=low; b=high; }
            default -> { r=high; g=low; b=high-(ramp-low); }
        }
        return r<<16 | g<<8 | b;
    }
    private CbcGcBloodColors() { }
}
