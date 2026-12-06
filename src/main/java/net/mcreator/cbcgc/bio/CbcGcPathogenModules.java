package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Physical module catalogue. Version-1 machine indices are migrated after the chemical/antiseptic merge.
 * The historical MVP field name is retained for existing callers.
 */
public final class CbcGcPathogenModules {

    public enum Category {
        SYMPTOMS,
        TRANSMISSION,
        RESISTANCE,
        STEALTH,
        LIFECYCLE
    }

    public record Module(String id, Category category, int maxLevel) {
        public String translationKey() {
            return "module.cbc_gc." + id;
        }
    }

    public static final List<Module> MVP = List.of(
        new Module("air_transmission", Category.TRANSMISSION, 5),
        new Module("contact_transmission", Category.TRANSMISSION, 5),
        new Module("object_transmission", Category.TRANSMISSION, 5),
        new Module("uv_resistance", Category.RESISTANCE, 5),
        new Module("antiseptic_resistance", Category.RESISTANCE, 5),
        new Module("drying_resistance", Category.RESISTANCE, 5),
        new Module("immune_masking", Category.STEALTH, 5),
        new Module("glycan_shield", Category.STEALTH, 5),
        new Module("rapid_onset", Category.LIFECYCLE, 5),
        new Module("persistence", Category.LIFECYCLE, 5),
        new Module("cough", Category.SYMPTOMS, 5),
        new Module("fever", Category.SYMPTOMS, 5),
        new Module("fatigue", Category.SYMPTOMS, 5),
        new Module("nausea", Category.SYMPTOMS, 5),
        new Module("bleeding", Category.SYMPTOMS, 5),
        new Module("blindness", Category.SYMPTOMS, 5),
        new Module("blood_transmission", Category.TRANSMISSION, 5),
        new Module("water_transmission", Category.TRANSMISSION, 5),
        new Module("dizziness", Category.SYMPTOMS, 5),
        new Module("headache", Category.SYMPTOMS, 5),
        new Module("chills", Category.SYMPTOMS, 5),
        new Module("tinnitus", Category.SYMPTOMS, 5),
        new Module("appetite_loss", Category.SYMPTOMS, 5),
        new Module("vomiting", Category.SYMPTOMS, 5),
        new Module("muscle_weakness", Category.SYMPTOMS, 5),
        new Module("convulsions", Category.SYMPTOMS, 5),
        new Module("coordination_loss", Category.SYMPTOMS, 5),
        new Module("photophobia", Category.SYMPTOMS, 5),
        new Module("confusion", Category.SYMPTOMS, 5),
        new Module("paralysis", Category.SYMPTOMS, 5),
        new Module("unconsciousness", Category.SYMPTOMS, 5),
        new Module("respiratory_distress", Category.SYMPTOMS, 5),
        new Module("organ_failure", Category.SYMPTOMS, 5),
        new Module("neurological_syndrome", Category.SYMPTOMS, 5),
        new Module("critical_exhaustion", Category.SYMPTOMS, 5),
        new Module("climate_adaptation", Category.RESISTANCE, 5),
        new Module("water_resistance", Category.RESISTANCE, 5),
        new Module("fire_resistance", Category.RESISTANCE, 5),
        new Module("filtration_resistance", Category.RESISTANCE, 5),
        new Module("symptom_masking", Category.STEALTH, 5),
        new Module("latency", Category.STEALTH, 5),
        new Module("false_signature", Category.STEALTH, 5),
        new Module("slow_progression", Category.LIFECYCLE, 5),
        new Module("dormancy", Category.LIFECYCLE, 5),
        new Module("cyclic_activity", Category.LIFECYCLE, 5),
        new Module("instability", Category.LIFECYCLE, 5),
        new Module("genome_stability", Category.LIFECYCLE, 5),
        new Module("livestock_transmission", Category.TRANSMISSION, 5)
    );

    public static int indexOf(String id) {
        id = canonicalId(id);
        for (int i = 0; i < MVP.size(); i++) {
            if (MVP.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** Read old items, pool configurations and specimens without exposing a second physical module. */
    public static String canonicalId(String id) {
        return "chemical_resistance".equals(id) ? "antiseptic_resistance" : id;
    }

    public static final int LEGACY_CHEMICAL_INDEX = 37;
    public static int migrateLegacyIndex(int index) {
        return index == LEGACY_CHEMICAL_INDEX ? indexOf("antiseptic_resistance")
                : index > LEGACY_CHEMICAL_INDEX ? index - 1 : index;
    }

    private CbcGcPathogenModules() {
    }
}
