package net.mcreator.cbcgc.bio;

import java.util.List;

/** Approved physical modules and pure coefficients. Does not pretend that infection/diagnostics exist. */
public final class CbcGcProgressionModules {
    public static final List<String> IDS = List.of("climate_adaptation", "water_resistance", "antiseptic_resistance",
            "fire_resistance", "filtration_resistance", "symptom_masking", "latency", "false_signature",
            "slow_progression", "dormancy", "cyclic_activity", "instability", "genome_stability");

    public record Modifiers(double climatePenaltyCompensation, double waterActivityLossReduction,
                            double antisepticSurvivalChance, double autoclaveSurvivalChance,
                            double openFireSurvivalChance, double filterEfficiencyMultiplier,
                            double lightSymptomChanceMultiplier, long latencyMinutes,
                            double falseSignatureChance, double activeDurationMultiplier,
                            long dormancyHours, long cyclicPhaseMinutes, double mutationMultiplier) { }

    public static boolean contains(String id) { return IDS.contains(id); }

    public static String descriptionKey(String id, int level) {
        if (!contains(id) || level < 1 || level > 5) throw new IllegalArgumentException("Unknown module or level");
        return "tooltip.cbc_gc.progression." + id + "." + level;
    }

    public static Modifiers calculate(int[] levels) {
        int fire = level(levels, "fire_resistance");
        int filter = level(levels, "filtration_resistance");
        int cycle = level(levels, "cyclic_activity");
        return new Modifiers(.15 * level(levels, "climate_adaptation"),
                .15 * level(levels, "water_resistance"), .02 * level(levels, "antiseptic_resistance"),
                .01 * fire, .01 * fire, filter == 0 ? 1 : 1 - (.04 + .04 * filter),
                1 - .15 * level(levels, "symptom_masking"), 5L * level(levels, "latency"),
                level(levels, "false_signature") == 0 ? 0 : .05 + .05 * level(levels, "false_signature"),
                1 + .15 * level(levels, "slow_progression"), 2L * level(levels, "dormancy"),
                cycle == 0 ? 0 : new long[]{30, 40, 50, 60, 90}[cycle - 1],
                (1 + .15 * level(levels, "instability")) * (1 - .15 * level(levels, "genome_stability")));
    }

    private static int level(int[] levels, String id) { return CbcGcPathogenStats.level(levels, id); }
    private CbcGcProgressionModules() { }
}
