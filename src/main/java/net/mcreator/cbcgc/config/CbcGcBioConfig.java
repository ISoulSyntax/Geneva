package net.mcreator.cbcgc.config;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Provisional costs are server-controlled; agreed quality/chance tables are not changed here. */
public final class CbcGcBioConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue AMINO_ASSEMBLY;
    private static final ModConfigSpec.IntValue NUCLEOTIDE_PER_MODULE;
    private static final ModConfigSpec.IntValue[] UPGRADE = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.IntValue ANALYSIS_TICKS, ANALYSIS_COST;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> BLOOD_POOLS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ADDITIONAL_ROUTE_POOLS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ADDITIONAL_MODULE_POOLS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> LIVESTOCK_POOLS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> HOSTILE_POOLS;
    private static final java.util.List<String> LIVESTOCK_DEFAULTS=java.util.List.of(
            "minecraft:zombie=livestock_transmission:1","minecraft:husk=livestock_transmission:1",
            "minecraft:drowned=livestock_transmission:1");
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> LEVEL_WEIGHTS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> SYMPTOM_WEIGHTS;
    private static final ModConfigSpec.IntValue SYMPTOM_CHANCE;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> SYRINGE_DAMAGE;
    private static final ModConfigSpec.BooleanValue TRANSMIT_PLAYERS;
    private static final ModConfigSpec.IntValue AIR_RADIUS,AIR_SECONDS,WATER_FOCUS,WATER_CELLS,AIR_CLOUDS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> WATER_HOURS;
    static {
        var b = new ModConfigSpec.Builder();
        b.comment("Initial costs, pending final progression balance. Applies only to NEW operations.").push("costs");
        AMINO_ASSEMBLY = b.defineInRange("aminoKitsPerAssembly",4,1,64);
        NUCLEOTIDE_PER_MODULE = b.comment("Per installed module. The nucleotide input holds one 64-item stack.")
                .defineInRange("nucleotideKitsPerModule",1,1,4);
        for (int i=0;i<4;i++) UPGRADE[i] = b.defineInRange("nucleotideUpgradeLevel"+(i+1),i+1,1,64);
        b.pop();
        b.comment("Provisional analyzer balance. No unique module effects are implemented yet.").push("analysis");
        ANALYSIS_TICKS = b.defineInRange("poweredTicks",200,1,30000);
        ANALYSIS_COST = b.defineInRange("nucleotideKits",1,1,64);
        LEVEL_WEIGHTS = b.defineList("levelWeights",java.util.List.of(50,28,14,6,2),
                v -> v instanceof Integer n && n >= 0 && n <= 1000000);
        BLOOD_POOLS = b.comment("entity_id=module_id:weight,module_id:weight. Only MONSTER donors are eligible, including in custom pools.")
                .defineList("mobPools",java.util.List.of(
                        "minecraft:spider=contact_transmission:3,object_transmission:2,bleeding:1",
                        "minecraft:cave_spider=contact_transmission:3,nausea:2,bleeding:1",
                        "minecraft:zombie=persistence:3,contact_transmission:2,fever:1",
                        "minecraft:husk=drying_resistance:3,persistence:2,fatigue:1",
                        "minecraft:drowned=persistence:3,contact_transmission:2,nausea:1",
                        "minecraft:skeleton=uv_resistance:3,object_transmission:2,fatigue:1",
                        "minecraft:stray=uv_resistance:3,persistence:2,fatigue:1",
                        "minecraft:creeper=air_transmission:3,object_transmission:2,rapid_onset:1",
                        "minecraft:enderman=immune_masking:3,glycan_shield:2,blindness:1",
                        "minecraft:witch=antiseptic_resistance:3,glycan_shield:2,nausea:1",
                        "minecraft:slime=contact_transmission:3,object_transmission:2,persistence:1",
                        "minecraft:silverfish=object_transmission:3,drying_resistance:2,fatigue:1"
                ),v -> v instanceof String s && s.length() <= 4096);
        ADDITIONAL_ROUTE_POOLS = b.comment("Additive route pools, separate so existing custom mobPools are not overwritten.")
                .defineList("additionalRoutePools",java.util.List.of("minecraft:spider=blood_transmission:1","minecraft:drowned=water_transmission:1"),
                         v -> v instanceof String s && s.length()<=4096);
        ADDITIONAL_MODULE_POOLS = b.comment("Additive progression-module loot. Provisional weights; existing mobPools are never overwritten.")
                .defineList("additionalModulePools",java.util.List.of(
                        "minecraft:drowned=water_resistance:2,dormancy:1",
                        "minecraft:witch=antiseptic_resistance:2,false_signature:1",
                        "minecraft:husk=fire_resistance:1,slow_progression:1",
                        "minecraft:spider=filtration_resistance:1,symptom_masking:1",
                        "minecraft:enderman=instability:1",
                        "minecraft:silverfish=genome_stability:1"), v -> v instanceof String s && s.length()<=4096);
        HOSTILE_POOLS = b.comment("Hostile sources replacing former passive-only drops, including on existing saves.")
                .defineList("additionalHostilePools",java.util.List.of("minecraft:stray=climate_adaptation:1",
                        "minecraft:cave_spider=latency:1,cyclic_activity:1"),v -> v instanceof String s && s.length()<=4096);
        LIVESTOCK_POOLS = b.comment("Additive livestock-route loot from hostile donors.")
                .defineList("additionalLivestockPools",LIVESTOCK_DEFAULTS,v -> v instanceof String s && s.length()<=4096);
        SYMPTOM_CHANCE = b.comment("Provisional percentage of results drawn from the global symptom pool, when a mob also has non-symptom modules.",
                        "Existing mobPools still define supported sources and non-symptom loot. Their symptom entries cannot bypass nucleotide tier gates.")
                .defineInRange("symptomChancePercent",50,1,100);
        SYMPTOM_WEIGHTS = b.comment("Group weights: light, medium, heavy; strictly descending positive values required (invalid lists use 70/25/5).",
                        "Basic nucleotides unlock light; purified light+medium; precision all three. Choose group first, then a uniform symptom in that group.",
                        "Weights are renormalized over unlocked groups. Physical module level is still rolled separately with levelWeights.")
                .defineList("symptomSeverityWeights",java.util.List.of(70,25,5),v -> v instanceof Integer n && n>=1 && n<=1000000);
        b.pop();
        b.push("syringe_skill");
        SYRINGE_DAMAGE = b.comment("Provisional damage chances at skill levels 1..4. Endpoints are fixed at 100% and 10%.",
                "Exactly four descending values between 10 and 100; invalid lists fall back to 82/64/46/28.")
                .defineList("intermediateDamageChances",java.util.List.of(82,64,46,28),v -> v instanceof Integer n && n>=10 && n<=100);
        b.pop();
        b.push("transmission");
        TRANSMIT_PLAYERS=b.comment("Allow natural infection of non-creative players, including injections. Operator infect is unaffected.").define("allowPlayerRecipients",true);
        AIR_RADIUS=b.comment("Base air radius for levels I-III; level IV adds 1 block, V adds 2. Applies to carriers and bioaerosol clouds.").defineInRange("airRadius",4,1,16);
        AIR_SECONDS=b.defineInRange("airCloudSeconds",120,1,3600);
        AIR_CLOUDS=b.defineInRange("maxAirCloudsPerLevel",128,1,1024);
        WATER_FOCUS=b.defineInRange("waterBlocksPerFocus",256,1,256);
        WATER_CELLS=b.defineInRange("maxWaterCellsPerLevel",4096,256,65536);
        WATER_HOURS=b.comment("Real hours of water contamination at water_transmission levels I-V.")
                .defineList("waterHoursByLevel",java.util.List.of(1,2,3,4,5),v->v instanceof Integer n && n>=1 && n<=168);
        b.pop(); SPEC = b.build();
    }
    public static void register(ModContainer container) { container.registerConfig(ModConfig.Type.SERVER,SPEC,"cbc_gc-bio-server.toml"); }
    public static int assemblyAminoCost() { return AMINO_ASSEMBLY.get(); }
    public static int assemblyNucleotideCost(int modules) { return modules * NUCLEOTIDE_PER_MODULE.get(); }
    public static int upgradeCost(int level) { return level >= 1 && level <= 4 ? UPGRADE[level-1].get() : 0; }
    public static int analysisTicks() { return ANALYSIS_TICKS.get(); }
    public static int analysisCost() { return ANALYSIS_COST.get(); }
    public static boolean transmitPlayers(){return TRANSMIT_PLAYERS.get();}
    public static int airRadius(){return AIR_RADIUS.get();}
    public static int airSeconds(){return AIR_SECONDS.get();}
    public static int maxAirClouds(){return AIR_CLOUDS.get();}
    public static int waterFocus(){return WATER_FOCUS.get();}
    public static int waterCells(){return WATER_CELLS.get();}
    public static long waterMillis(int level){var h=WATER_HOURS.get();return (h.size()==5?h.get(level-1):level)*3_600_000L;}
    public static java.util.List<? extends String> bloodPools() { return BLOOD_POOLS.get(); }
    public static java.util.List<? extends String> additionalRoutePools() { return ADDITIONAL_ROUTE_POOLS.get(); }
    public static java.util.List<? extends String> additionalModulePools() { return ADDITIONAL_MODULE_POOLS.get(); }
    public static java.util.List<? extends String> hostilePools() { return HOSTILE_POOLS.get(); }
    public static java.util.List<? extends String> livestockPools() {
        var pools=LIVESTOCK_POOLS.get();
        return pools.equals(java.util.List.of("minecraft:chicken=livestock_transmission:1",
                "minecraft:sheep=livestock_transmission:1","minecraft:cow=livestock_transmission:1"))
                ?LIVESTOCK_DEFAULTS:pools;
    }
    public static java.util.List<? extends Integer> levelWeights() { return LEVEL_WEIGHTS.get(); }
    public static int symptomChancePercent() { return SYMPTOM_CHANCE.get(); }
    public static java.util.List<? extends Integer> symptomSeverityWeights() {
        var values=SYMPTOM_WEIGHTS.get();
        return values.size()==3 && values.get(0)>values.get(1) && values.get(1)>values.get(2)
                ? values : java.util.List.of(70,25,5);
    }
    public static int syringeDamageChance(int level) {
        if(level<=0) return 100;
        if(level>=5) return 10;
        var values=SYRINGE_DAMAGE.get();
        boolean valid=values.size()==4;
        if(valid) for(int i=1;i<4;i++) if(values.get(i)>values.get(i-1)) valid=false;
        return valid?values.get(level-1):new int[]{82,64,46,28}[level-1];
    }
    private CbcGcBioConfig() { }
}
