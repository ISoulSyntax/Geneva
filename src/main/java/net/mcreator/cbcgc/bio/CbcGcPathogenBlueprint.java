package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** Strict reader for the existing physical workbench configuration. Stored module identity uses IDs, never indices. */
public final class CbcGcPathogenBlueprint {
    public static final int MAX_CONFIG_LENGTH = 8192;
    private final String config;
    private final int[] levels;
    private final CbcGcPathogenStats.Stats stats;
    private final CbcGcHostResponseProfile hostResponse;

    private CbcGcPathogenBlueprint(String config, int[] levels, CbcGcPathogenStats.Stats stats) {
        this.config = config; this.levels = levels.clone(); this.stats = stats;
        var progression=CbcGcProgressionModules.calculate(levels);
        this.hostResponse=new CbcGcHostResponseProfile(CbcGcPathogenType.VIRUS,stats.replication(),
                CbcGcPathogenStats.level(levels,"persistence"),1-stats.immuneStealth()/100.0,
                stats.immuneResponseMultiplier(),CbcGcPathogenStats.level(levels,"rapid_onset"),
                CbcGcPathogenStats.level(levels,"slow_progression"),
                progression.dormancyHours()*60*60_000L,progression.cyclicPhaseMinutes()*60_000L);
    }

    public String config() { return config; }
    /** Validated first chassis slot, delimited by the mandatory capsid slot. */
    public String genome() { return config.substring("chassis=genome:".length(),config.indexOf(',')); }
    public int[] levels() { return levels.clone(); }
    public int level(String id) { return CbcGcPathogenStats.level(levels, id); }
    public CbcGcPathogenStats.Stats stats() { return stats; }
    public CbcGcHostResponseProfile hostResponse() {
        return hostResponse;
    }

    public static Optional<CbcGcPathogenBlueprint> parse(String config) {
        if (config == null || config.length() > MAX_CONFIG_LENGTH || !config.startsWith("chassis=")) return Optional.empty();
        String[] sections = config.split(";modules=", -1);
        if (sections.length != 2 || sections[1].isEmpty()) return Optional.empty();
        String[] parts = sections[0].substring(8).split(",", -1);
        if (parts.length != 4) return Optional.empty();
        var body = new ItemStack[4];
        var slots = CbcGcChassisItem.SlotType.values();
        for (int i = 0; i < 4; i++) {
            String prefix = slots[i].name().toLowerCase(Locale.ROOT);
            String[] pair = parts[i].split(":", -1);
            if (pair.length != 2 || !pair[0].equals(prefix) || !pair[1].matches("[a-z0-9_]{1,64}")) return Optional.empty();
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cbc_gc", prefix + "_" + pair[1]));
            if (!(item instanceof CbcGcChassisItem chassis) || chassis.getSlotType() != slots[i]
                    || !chassis.getVariant().equals(pair[1])) return Optional.empty();
            body[i] = new ItemStack(item);
        }
        var levels = new int[CbcGcPathogenModules.MVP.size()];
        String[] modules = sections[1].split(",", -1);
        if (modules.length > levels.length + 1) return Optional.empty(); // Both old IDs may be present.
        var seen = new HashSet<String>();
        var canonical = new LinkedHashMap<String,Integer>();
        boolean legacy = false;
        for (String module : modules) {
            String[] pair = module.split(":", -1);
            if (pair.length != 2 || !pair[1].matches("[1-5]") || !seen.add(pair[0])) return Optional.empty();
            String id = CbcGcPathogenModules.canonicalId(pair[0]);
            legacy |= !id.equals(pair[0]);
            int index = CbcGcPathogenModules.indexOf(id);
            if (index < 0) return Optional.empty();
            int value = pair[1].charAt(0) - '0';
            levels[index] = Math.max(levels[index], value);
            canonical.merge(id, value, Math::max); // Merge aliases, never add their levels.
        }
        var stats = CbcGcPathogenStats.calculate(body, levels);
        if (stats.validationError() != CbcGcChassisRules.Error.NONE || stats.craftChance() <= 0) return Optional.empty();
        if (legacy) config = sections[0] + ";modules=" + canonical.entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue()).collect(java.util.stream.Collectors.joining(","));
        return Optional.of(new CbcGcPathogenBlueprint(config, levels, stats));
    }
}
