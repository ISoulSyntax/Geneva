package net.mcreator.cbcgc.bio;

import java.util.List;

/** Physical symptom modules, not an infection/attack scheduler. Severity is independent of module level. */
public final class CbcGcSymptomModules {
    public enum Severity {
        LIGHT(1, "basic"), MEDIUM(2, "purified"), HEAVY(3, "precision");

        private final int tier;
        private final String quality;

        Severity(int tier, String quality) { this.tier = tier; this.quality = quality; }
        public int nucleotideTier() { return tier; }
        public String kitId() { return quality + "_nucleotide_kit"; }
        public String translationKey() { return "symptom.cbc_gc.severity." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Symptom(String id, Severity severity) {
        public String descriptionKey(int level) {
            if (level < 1 || level > 5) throw new IllegalArgumentException("Symptom level must be I-V");
            return "tooltip.cbc_gc.symptom." + id + "." + level;
        }
    }

    public static final List<Symptom> ALL = List.of(
            new Symptom("cough", Severity.LIGHT),
            new Symptom("nausea", Severity.LIGHT),
            new Symptom("fatigue", Severity.LIGHT),
            new Symptom("dizziness", Severity.LIGHT),
            new Symptom("headache", Severity.LIGHT),
            new Symptom("chills", Severity.LIGHT),
            new Symptom("fever", Severity.LIGHT),
            new Symptom("tinnitus", Severity.LIGHT),
            new Symptom("appetite_loss", Severity.LIGHT),
            new Symptom("vomiting", Severity.MEDIUM),
            new Symptom("muscle_weakness", Severity.MEDIUM),
            new Symptom("convulsions", Severity.MEDIUM),
            new Symptom("coordination_loss", Severity.MEDIUM),
            new Symptom("photophobia", Severity.MEDIUM),
            new Symptom("confusion", Severity.HEAVY),
            new Symptom("bleeding", Severity.HEAVY),
            new Symptom("paralysis", Severity.HEAVY),
            new Symptom("blindness", Severity.HEAVY),
            new Symptom("unconsciousness", Severity.HEAVY),
            new Symptom("respiratory_distress", Severity.HEAVY),
            new Symptom("organ_failure", Severity.HEAVY),
            new Symptom("neurological_syndrome", Severity.HEAVY),
            new Symptom("critical_exhaustion", Severity.HEAVY));

    public static Symptom find(String id) {
        for (var symptom : ALL) if (symptom.id().equals(id)) return symptom;
        return null;
    }

    private CbcGcSymptomModules() { }
}
