package net.mcreator.cbcgc.config;

import net.mcreator.cbcgc.particle.fog.FogQuality;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** CLIENT only. Never synchronized to or read by the server. */
public final class CbcGcFogClientConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<FogQuality> QUALITY;
    private static final ModConfigSpec.BooleanValue LEGACY_BLOCKS;
    private static final ModConfigSpec.BooleanValue EXPERIMENTAL_FOG;
    static {
        var b=new ModConfigSpec.Builder();
        QUALITY=b.comment("Decorative fog only: LOW, MEDIUM, HIGH, ULTRA. No gameplay effects.")
                .defineEnum("quality",FogQuality.HIGH);
        LEGACY_BLOCKS=b.comment("Show the legacy cubic gas-cell overlay. F10 toggles this locally; particles and gameplay are unaffected.")
                .define("legacyBlocksVisible",true);
        EXPERIMENTAL_FOG=b.comment("Opt in to the unfinished decorative fog. False restores original small gas particles.")
                .define("experimentalFog",false);
        SPEC=b.build();
    }
    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT,SPEC,"cbc_gc-fog-client.toml");
    }
    public static FogQuality quality() { return QUALITY.get(); }
    public static void quality(FogQuality value) { QUALITY.set(value);SPEC.save(); }
    public static boolean legacyBlocksVisible() { return LEGACY_BLOCKS.get(); }
    public static boolean experimentalFog() { return EXPERIMENTAL_FOG.get(); }
    public static boolean toggleLegacyBlocks() {
        boolean visible=!LEGACY_BLOCKS.get();LEGACY_BLOCKS.set(visible);SPEC.save();return visible;
    }
    private CbcGcFogClientConfig() {}
}
