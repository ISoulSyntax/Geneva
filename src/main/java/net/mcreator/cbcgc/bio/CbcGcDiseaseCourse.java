package net.mcreator.cbcgc.bio;

/** Stateless course calculator. No attachment, infection assignment, attack scheduling or offline catch-up. */
public final class CbcGcDiseaseCourse {
    public static final long BASE_ACTIVE_MILLIS = 4L * 60 * 60 * 1000;
    public static final long MAX_MILLIS = 168L * 60 * 60 * 1000;
    public enum Phase { INCUBATION, LATENT, ACTIVE, DORMANT, FINISHED }
    public record Snapshot(Phase phase, double activeProgress) {
        /** Initial balance curves; multiply an individual symptom's base chance, not loot rarity. */
        public double symptomMultiplier(CbcGcSymptomModules.Severity severity) {
            if (phase != Phase.ACTIVE) return 0;
            return switch (severity) {
                case LIGHT -> 1 - .25 * activeProgress;
                case MEDIUM -> .20 + .80 * activeProgress;
                case HEAVY -> activeProgress <= 1.0 / 3 ? 0 : (3 * activeProgress - 1) / 2;
            };
        }
    }

    /**
     * Ages/durations are real milliseconds. Caller supplies base active duration (not invented here)
     * and already-calculated incubation, plus actually elapsed dormant time. Dormancy placement and
     * recurring cycles belong to the future persistent infection controller, not this calculator.
     */
    public static Snapshot evaluate(long ageMillis, long incubationMillis, long baseActiveMillis,
                                    long dormantElapsedMillis, boolean dormant, int[] levels) {
        var mods = CbcGcProgressionModules.calculate(levels);
        double durationMultiplier = mods.activeDurationMultiplier()
                * (1 + .15 * CbcGcPathogenStats.level(levels, "persistence"));
        return evaluateFrozen(ageMillis, incubationMillis, mods.latencyMinutes() * 60_000L,
                Math.round(Math.max(1, clamp(baseActiveMillis)) * durationMultiplier), dormantElapsedMillis, dormant);
    }

    /** Frozen server-assigned durations survive restarts without applying module multipliers a second time. */
    public static Snapshot evaluateFrozen(long ageMillis, long incubationMillis, long latencyMillis,
                                          long activeMillis, long dormantElapsedMillis, boolean dormant) {
        long age = clamp(ageMillis);
        if (age >= MAX_MILLIS) return new Snapshot(Phase.FINISHED, 1);
        long incubation = clamp(incubationMillis);
        if (age < incubation) return new Snapshot(Phase.INCUBATION, 0);
        long activeStart = Math.min(MAX_MILLIS, incubation + clamp(latencyMillis));
        if (age < activeStart) return new Snapshot(Phase.LATENT, 0);
        long activeDuration = Math.max(1, Math.min(MAX_MILLIS - activeStart, clamp(activeMillis)));
        long paused = Math.min(age - activeStart, clamp(dormantElapsedMillis));
        long activeAge = age - activeStart - paused;
        double progress = Math.min(1, activeAge / (double) activeDuration);
        if (progress >= 1) return new Snapshot(Phase.FINISHED, 1);
        return new Snapshot(dormant ? Phase.DORMANT : Phase.ACTIVE, progress);
    }

    private static long clamp(long millis) { return Math.max(0, Math.min(MAX_MILLIS, millis)); }
    private CbcGcDiseaseCourse() { }
}
