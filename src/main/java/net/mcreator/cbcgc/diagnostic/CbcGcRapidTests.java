package net.mcreator.cbcgc.diagnostic;

import java.util.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Targeted fictional assay. Snapshot includes non-transmissible strains; vessel contamination also counts. */
public final class CbcGcRapidTests {
    public static boolean isReport(CompoundTag report){return report.getBoolean("RapidTest");}
    public static Optional<UUID> reference(ItemStack tube) {
        return CbcGcSafeReferences.token(tube);
    }
    /** Empty means invalid/unverifiable specimen, not a negative result. */
    public static Optional<Boolean> detect(ServerLevel level,ItemStack tube,UUID reference) {
        var target=CbcGcSafeReferences.get(level).target(reference);
        if(target.isEmpty())return Optional.empty();
        if(!tube.is(CbcGcModItems.TEST_TUBE) || !CbcGcTubePathogens.validContents(tube))return Optional.empty();
        var sample=CbcGcTubePathogens.blood(tube);
        if(sample==null)return Optional.empty();
        return CbcGcImmuneData.get(level).analyze(sample)
                .map(analysis->analysis.strains().stream().anyMatch(entry->entry.genome().equals(target.get()))
                        || CbcGcTubePathogens.contents(tube).stream().anyMatch(trace->trace.strain().equals(target.get())));
    }
    public static List<Component> lines(CompoundTag r) {
        return List.of(Component.translatable("rapid.cbc_gc.title"),
                Component.translatable("diagnostic.cbc_gc.patient",r.getString("Donor")),
                Component.translatable("molecular.cbc_gc.collected",CbcGcDiagnosticReports.date(r,"CollectedAtMillis")),
                Component.translatable("molecular.cbc_gc.analyzed",CbcGcDiagnosticReports.date(r,"AnalyzedAtMillis")),
                Component.translatable("rapid.cbc_gc.target",r.hasUUID("Target")?r.getUUID("Target").toString():"—"),
                Component.translatable(r.getBoolean("Detected")?"rapid.cbc_gc.positive":"rapid.cbc_gc.negative"),
                Component.translatable("rapid.cbc_gc.limited"));
    }
    private CbcGcRapidTests(){}
}
