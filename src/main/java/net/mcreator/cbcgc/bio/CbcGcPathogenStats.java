package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.minecraft.world.item.ItemStack;

/**
 * Серверный расчёт характеристик патогена. Клиент получает только результат
 * через data slots; сам ничего не считает.
 */
public final class CbcGcPathogenStats {

    public record Stats(
            int incubationMinutes,
            double replication,
            int environmentStability,
            int immuneStealth,
            int diagnosticStealth,
            int drugResistance,
            double mutationPerHour,
            double diseaseDurationMultiplier,
            int moduleCount,
            int moduleThreshold,
            int overCapPenalty,
            int levelPenalty,
            int craftChance,
            int compatibilityDelta,
            int hardModuleLimit,
            int entryEnvironmentStability,
            int incubationEnvironmentStability,
            double tissueDamageMultiplier,
            double immuneResponseMultiplier,
            CbcGcChassisRules.Error validationError
    ) {
    }

    public static Stats calculate(ItemStack[] chassis, int[] levels) {
        String genome = variant(chassis, CbcGcChassisItem.SlotType.GENOME);
        String capsid = variant(chassis, CbcGcChassisItem.SlotType.CAPSID);
        String envelope = variant(chassis, CbcGcChassisItem.SlotType.ENVELOPE);
        String surface = variant(chassis, CbcGcChassisItem.SlotType.SURFACE);

        int threshold = 5;
        int environment = 20;
        int immune = capsid.equals("brick")?0:20;
        int diagnostic = capsid.equals("brick")?0:20;
        int drug = 0;
        double incubation = 1.0;
        double replication = 1.0;
        double mutation = 1.0;
        double duration = 1.0;

        CbcGcChassisModifiers.Modifiers genomeMods = CbcGcChassisModifiers.of(CbcGcChassisItem.SlotType.GENOME, genome);
        CbcGcChassisModifiers.Modifiers capsidMods = CbcGcChassisModifiers.of(CbcGcChassisItem.SlotType.CAPSID, capsid);
        CbcGcChassisModifiers.Modifiers envelopeMods = CbcGcChassisModifiers.of(CbcGcChassisItem.SlotType.ENVELOPE, envelope);
        CbcGcChassisModifiers.Modifiers surfaceMods = CbcGcChassisModifiers.of(CbcGcChassisItem.SlotType.SURFACE, surface);

        for(var mods:new CbcGcChassisModifiers.Modifiers[]{genomeMods,capsidMods,envelopeMods,surfaceMods}) {
            threshold+=mods.threshold(); environment+=mods.environment(); immune+=mods.immune(); drug+=mods.drug();
            incubation*=mods.incubation(); replication*=mods.replication(); mutation*=mods.mutation();
        }

        int moduleCount = 0;
        int levelSum = 0;
        for (int i = 0; i < levels.length; i++) {
            int level = Math.max(0, Math.min(5, levels[i]));
            if (level > 0) {
                moduleCount++;
            }
            levelSum += level;
        }

        int rapid = level(levels, "rapid_onset");
        incubation *= (1.0 - 0.10 * rapid);
        immune += 5 * level(levels, "immune_masking");
        diagnostic += 5 * level(levels, "glycan_shield");
        duration *= (1.0 + 0.15 * level(levels, "persistence"));
        var progression = CbcGcProgressionModules.calculate(levels);
        duration *= progression.activeDurationMultiplier();
        mutation *= progression.mutationMultiplier();

        if (capsidMods.capsHardLimit()) {
            threshold = Math.min(threshold, 5);
        }
        threshold = Math.max(1, Math.min(CbcGcPathogenModules.MVP.size(), threshold));
        int hardLimit=CbcGcChassisRules.hardLimit(chassis);
        if(genome.equals("ssrna_rt")) threshold=Math.min(threshold,3); // Hard nerf cannot be raised; negative chassis modifiers still matter.

        int overCap = 0;
        for(int n=threshold+1;n<=moduleCount;n++) overCap+=n*(n-threshold);
        if(capsid.equals("helical")) {
            overCap=(int)Math.ceil(overCap*.5);
            int penalty=10*Math.max(0,moduleCount-threshold);
            immune-=penalty; drug-=penalty;
        }
        int levelPenalty = levelSum * 2;
        int chance = Math.max(0, Math.min(100, 100 - levelPenalty - overCap));
        var error=CbcGcChassisRules.validate(chassis,levels,true);
        if(error!=CbcGcChassisRules.Error.NONE) chance=0;
        int compatibilityDelta=0;
        for(int i=0;i<4;i++) compatibilityDelta+=CbcGcChassisModifiers.compatibilityDelta(CbcGcChassisItem.SlotType.values()[i],CbcGcChassisRules.variant(chassis,i));

        int incubationMinutes = Math.max(2, (int) Math.round(30.0 * incubation));

        return new Stats(
                incubationMinutes,
                Math.max(0.1, replication),
                clamp(environment),
                clamp(immune),
                clamp(diagnostic),
                clamp(drug),
                Math.max(0.0, Math.min(1.75, mutation)),
                Math.max(1.0, duration),
                moduleCount,
                threshold,
                overCap,
                levelPenalty,
                chance,
                compatibilityDelta,
                hardLimit,
                clamp(environment-(genome.equals("ssrna_rt")?100:0)),
                capsid.equals("conical")?95:clamp(environment),
                capsid.equals("bullet")?.5:1,
                envelope.equals("naked")?1.25:1,
                error
        );
    }

    public static int level(int[] levels, String id) {
        int index = CbcGcPathogenModules.indexOf(id);
        return index >= 0 && index < levels.length ? Math.max(0, Math.min(5, levels[index])) : 0;
    }

    private static String variant(ItemStack[] chassis, CbcGcChassisItem.SlotType type) {
        int index = type.ordinal();
        if (index >= chassis.length) {
            return "";
        }
        ItemStack stack = chassis[index];
        if (stack.isEmpty() || !(stack.getItem() instanceof CbcGcChassisItem item)) {
            return "";
        }
        return item.getSlotType() == type ? item.getVariant() : "";
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(90, value));
    }

    private CbcGcPathogenStats() {
    }
}
