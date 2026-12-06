package net.mcreator.cbcgc.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;

public final class CbcGcFlameClientConfig {
    private static final ModConfigSpec.Builder BUILDER=new ModConfigSpec.Builder();
    public static final ModConfigSpec.DoubleValue PARTICLES=BUILDER.comment("Flamethrower particle density, client only")
            .defineInRange("particleDensity",1D,.15D,2D);
    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE=BUILDER.comment("Small visual camera vibration while firing")
            .define("cameraShake",true);
    public static final ModConfigSpec.BooleanValue DYNAMIC_LIGHT=BUILDER.comment("Real client block lighting along the jet; no world blocks are placed")
            .define("dynamicLight",true);
    public static final ModConfigSpec.BooleanValue HEAT_DISTORTION=BUILDER.comment("Depth-masked heat refraction around the jet; disable for incompatible shader packs")
            .define("heatDistortion",true);
    public static final ModConfigSpec.BooleanValue SHADER_VANILLA_PARTICLES=BUILDER.comment("Manual opt-in fallback: use vanilla particles with an active Iris pack. False preserves our own effects. This is NOT an automatic render-health check.")
            .define("shaderVanillaParticles",false);
    private static final ModConfigSpec SPEC=BUILDER.build();
    public static void register(ModContainer container) { container.registerConfig(ModConfig.Type.CLIENT,SPEC,"cbc_gc-flamethrower-client.toml"); }
    private CbcGcFlameClientConfig() { }
}
