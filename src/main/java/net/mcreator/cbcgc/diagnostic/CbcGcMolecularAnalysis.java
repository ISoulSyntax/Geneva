package net.mcreator.cbcgc.diagnostic;

import java.util.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** One target, one frozen specimen, one number. No hidden lists or inferred treatment verdicts. */
public final class CbcGcMolecularAnalysis {
    public enum Failure { NONE, REFERENCE, SAMPLE, LEGACY, CONTAMINATION }
    public record Reading(int units,Failure failure) {}
    public static boolean isReport(CompoundTag report){return report.getBoolean("Molecular");}
    public static java.util.OptionalInt measure(ServerLevel level,ItemStack tube,ItemStack reference) {
        var reading=inspect(level,tube,reference);
        return reading.failure()==Failure.NONE?java.util.OptionalInt.of(reading.units()):java.util.OptionalInt.empty();
    }
    public static Reading inspect(ServerLevel level,ItemStack tube,ItemStack reference) {
        var token=CbcGcSafeReferences.token(reference);
        if(token.isEmpty())return new Reading(0,Failure.REFERENCE);
        var target=CbcGcSafeReferences.get(level).target(token.get());
        if(target.isEmpty())return new Reading(0,Failure.REFERENCE);
        if(!tube.is(CbcGcModItems.TEST_TUBE) || !CbcGcTubePathogens.validContents(tube))return new Reading(0,Failure.SAMPLE);
        var sample=CbcGcTubePathogens.blood(tube);
        if(CbcGcImmuneData.get(level).analyze(sample).isEmpty())return new Reading(0,Failure.SAMPLE);
        var result=CbcGcImmuneData.get(level).molecularLoad(sample,target.get());
        if(result.isEmpty())return new Reading(0,Failure.LEGACY);
        // A newly contaminated sample has no measured quantity for its added material.
        if(result.isPresent() && result.getAsInt()==0 && CbcGcTubePathogens.contents(tube).stream()
                .anyMatch(trace->trace.strain().equals(target.get())))return new Reading(0,Failure.CONTAMINATION);
        return new Reading(result.getAsInt(),Failure.NONE);
    }
    public static List<Component> lines(CompoundTag r) {
        return List.of(Component.translatable("molecular.cbc_gc.title"),
                Component.translatable("diagnostic.cbc_gc.patient",r.getString("Donor")),
                Component.translatable("molecular.cbc_gc.collected",date(r,"CollectedAtMillis")),
                Component.translatable("molecular.cbc_gc.analyzed",date(r,"AnalyzedAtMillis")),
                Component.translatable("rapid.cbc_gc.target",r.hasUUID("Target")?r.getUUID("Target").toString():"—"),
                Component.translatable("molecular.cbc_gc.units",r.getInt("Units")));
    }
    public static String date(CompoundTag r,String key) {
        return CbcGcDiagnosticReports.date(r,key);
    }
    private CbcGcMolecularAnalysis(){}
}
