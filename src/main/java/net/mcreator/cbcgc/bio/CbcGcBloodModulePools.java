package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import java.util.*;

/** Supported mob loot plus tier-gated global symptoms. Group rarity is independent of group size and module level. */
public final class CbcGcBloodModulePools {
    private record Entry(String id, int weight) { }
    /** A sample records the donor type, not temporary aggression towards a player. */
    public static boolean hostile(ResourceLocation source) {
        return source!=null && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(source)
                .filter(type->type.getCategory()==net.minecraft.world.entity.MobCategory.MONSTER).isPresent();
    }

    public static CbcGcModuleData roll(ResourceLocation source, CbcGcBioQuality quality, RandomSource random) {
        if (quality == null || !hostile(source)) return null;
        var entries = new ArrayList<Entry>();
        int configuredEntries = 0;
        var rows=new ArrayList<String>(CbcGcBioConfig.bloodPools()); rows.addAll(CbcGcBioConfig.additionalRoutePools());
        rows.addAll(CbcGcBioConfig.additionalModulePools());
        rows.addAll(CbcGcBioConfig.hostilePools());
        rows.addAll(CbcGcBioConfig.livestockPools());
        for (String row : rows) {
            String[] parts = row.split("=",-1);
            if (parts.length != 2 || !parts[0].trim().equals(source.toString())) continue;
            try {
                for (String token : parts[1].split(",")) {
                    String[] pair = token.trim().split(":",-1);
                    if (pair.length == 2) pair[0] = CbcGcPathogenModules.canonicalId(pair[0]);
                    if (pair.length != 2 || CbcGcPathogenModules.indexOf(pair[0]) < 0) return null;
                    int weight = Integer.parseInt(pair[1]);
                    if (weight < 1 || weight > 1000000) return null;
                    if (++configuredEntries > 128) return null;
                    // Old/custom pools may contain bleeding or blindness. They must not bypass tier gates
                    // or bias group rarity. All symptoms now come from the severity-first global pool.
                    if (CbcGcSymptomModules.find(pair[0]) == null) entries.add(new Entry(pair[0],weight));
                }
            } catch (NumberFormatException ignored) { return null; }
        }
        var weights = CbcGcBioConfig.levelWeights();
        if (configuredEntries == 0 || weights.size() != 5
                || weights.stream().anyMatch(w -> w == null || w < 0 || w > 1000000)) return null;
        int levelSum = weights.stream().mapToInt(Integer::intValue).sum();
        if (levelSum <= 0) return null;
        String id;
        if (entries.isEmpty() || random.nextInt(100) < CbcGcBioConfig.symptomChancePercent()) {
            // Quality opens severity groups; it does not determine the physical module's I-V level.
            int groups = quality.ordinal() + 1;
            var severityWeights = CbcGcBioConfig.symptomSeverityWeights();
            int sum = 0;
            for (int i = 0; i < groups; i++) sum += severityWeights.get(i);
            int choice = random.nextInt(sum), severity = 0;
            for (int i = 0; i < groups; i++) {
                choice -= severityWeights.get(i);
                if (choice < 0) { severity = i; break; }
            }
            var group = CbcGcSymptomModules.Severity.values()[severity];
            var symptoms = CbcGcSymptomModules.ALL.stream().filter(s -> s.severity() == group).toList();
            id = symptoms.get(random.nextInt(symptoms.size())).id();
        } else {
            int sum = entries.stream().mapToInt(Entry::weight).sum();
            int choice = random.nextInt(sum);
            id = entries.getFirst().id();
            for (var entry : entries) { choice -= entry.weight(); if (choice < 0) { id = entry.id(); break; } }
        }
        int levelChoice = random.nextInt(levelSum), level = 1;
        for (int i=0;i<5;i++) { levelChoice -= weights.get(i); if (levelChoice < 0) { level=i+1; break; } }
        var data = new CbcGcModuleData(id,level,source,false,1);
        return data.valid() ? data : null;
    }
    private CbcGcBloodModulePools() { }
}
