package net.mcreator.cbcgc.bio;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/** One biome profile, not a season system. Multipliers for future infection/environment consumers. */
public final class CbcGcBiomeEffects {
    public enum Profile {
        SNOWY("snowy", -.50, -.20, 0, 0, true),
        COOL_TAIGA("cool_taiga", -.25, -.10, 0, 0, true),
        JUNGLE("jungle", 0, -.10, .15, -.20, false),
        SWAMP("swamp", .10, -.10, .10, .20, false),
        SAVANNA("savanna", -.10, -.05, 0, -.20, false),
        ARID("arid", -.20, -.10, -.10, -.40, false),
        NEUTRAL(null, 0, 0, 0, 0, false);

        private final TagKey<Biome> tag;
        private final double environment, immune, transmission, drying;
        private final boolean cold;

        Profile(String tag, double environment, double immune, double transmission, double drying, boolean cold) {
            this.tag = tag == null ? null : TagKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath("cbc_gc", "bio_climate/" + tag));
            this.environment = environment; this.immune = immune;
            this.transmission = transmission; this.drying = drying; this.cold = cold;
        }
    }

    public record Multipliers(double environment, double hostImmuneResponse, double transmission, double dryingResistance) { }

    /** Enum order defines explicit priority; snowy taiga must not stack both profiles. */
    public static Profile profile(Holder<Biome> biome) {
        for (var profile : Profile.values()) if (profile.tag != null && biome.is(profile.tag)) return profile;
        return Profile.NEUTRAL;
    }

    public static Multipliers calculate(Profile profile, int[] levels) {
        double compensation = CbcGcProgressionModules.calculate(levels).climatePenaltyCompensation();
        double environmentDelta = profile.environment;
        if (profile.cold && environmentDelta < 0) environmentDelta *= 1 - compensation;
        double dryingDelta = profile.drying < 0 ? profile.drying * (1 - compensation) : profile.drying;
        return new Multipliers(1 + environmentDelta, 1 + profile.immune, 1 + profile.transmission, 1 + dryingDelta);
    }

    /** A biome never opens a transmission route that the strain does not have. */
    public static double transmissionChance(double baseChance, boolean routeInstalled, Multipliers multipliers) {
        return routeInstalled ? Math.max(0, Math.min(1, baseChance * multipliers.transmission())) : 0;
    }

    private CbcGcBiomeEffects() { }
}
