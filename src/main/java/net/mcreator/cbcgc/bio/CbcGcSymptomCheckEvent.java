package net.mcreator.cbcgc.bio;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

/** Server integration point; no symptom implementation is implied by emitting a due check. */
public final class CbcGcSymptomCheckEvent extends Event {
    private final LivingEntity entity;
    private final CbcGcInfection infection;
    private final CbcGcDiseaseCourse.Snapshot snapshot;

    public CbcGcSymptomCheckEvent(LivingEntity entity, CbcGcInfection infection, CbcGcDiseaseCourse.Snapshot snapshot) {
        this.entity = entity; this.infection = infection; this.snapshot = snapshot;
    }
    public LivingEntity entity() { return entity; }
    public CbcGcInfection infection() { return infection; }
    public CbcGcDiseaseCourse.Snapshot snapshot() { return snapshot; }
    public int effectiveLevel(String id) {
        return CbcGcImmuneData.symptomsSuppressed(entity,infection.strainId())?0:
                infection.symptomLevel(id,CbcGcImmuneData.protection(entity,infection.strainId()));
    }
    /** Only installed symptoms are eligible; suppression affects light symptoms, never damage or heavier symptoms. */
    public double probabilityMultiplier(String symptomId) {
        var symptom = CbcGcSymptomModules.find(symptomId);
        if (symptom == null || effectiveLevel(symptomId) == 0 || snapshot.phase()!=CbcGcDiseaseCourse.Phase.ACTIVE) return 0;
        double protection=CbcGcImmuneData.protection(entity,infection.strainId());
        double multiplier=infection.symptomFrequency(symptomId,protection);
        if (symptom.severity() == CbcGcSymptomModules.Severity.LIGHT)
            multiplier *= CbcGcProgressionModules.calculate(infection.blueprint().levels()).lightSymptomChanceMultiplier();
        return multiplier;
    }

    /** Default start chance by severity; explicitly approved symptom tables override this shared baseline. */
    public double baseChance(String symptomId) {
        int level=effectiveLevel(symptomId);
        var symptom=CbcGcSymptomModules.find(symptomId);
        if(level<1 || symptom==null) return 0;
        if(symptomId.equals("vomiting")) return .05+.05*level;
        if(symptomId.equals("bleeding")) return .05+.05*level;
        if(symptomId.equals("unconsciousness")) return new double[]{.03,.05,.08,.10,.12}[level-1];
        return switch(symptom.severity()) {
            case LIGHT -> .10+.05*level;
            case MEDIUM -> .05+.05*level;
            case HEAVY -> .05*level;
        };
    }

    public double effectiveChance(String symptomId) {
        return baseChance(symptomId)*probabilityMultiplier(symptomId);
    }
}
