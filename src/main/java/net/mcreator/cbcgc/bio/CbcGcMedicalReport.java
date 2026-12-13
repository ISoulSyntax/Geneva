package net.mcreator.cbcgc.bio;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import java.util.ArrayList;
import java.util.List;

/** Public, already-authorized analysis output. Never contains compatibility pairs. */
public final class CbcGcMedicalReport {
    public static final String KEY="cbc_gc_medical_report";
    public static String innateCode(CompoundTag report) {
        String code=report.getString("Immune");
        return code.substring(0,Math.min(code.length(),14));
    }
    public static CompoundTag get(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY).copy();
    }
    public static boolean matches(ItemStack paper,ItemStack tube) {
        var blood=net.mcreator.cbcgc.item.CbcGcSyringeItem.sample(tube);
        var report=get(paper);
        return paper.is(Items.PAPER) && blood!=null && blood.snapshotId().isPresent()
                && report.hasUUID("Snapshot") && blood.snapshotId().get().equals(report.getUUID("Snapshot"));
    }
    public static List<Component> lines(CompoundTag report) {
        if(net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.isReport(report))
            return net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.lines(report);
        if(net.mcreator.cbcgc.diagnostic.CbcGcRapidTests.isReport(report))
            return net.mcreator.cbcgc.diagnostic.CbcGcRapidTests.lines(report);
        if(net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.isDiagnostic(report))
            return net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.lines(report);
        var out=new ArrayList<Component>();
        out.add(Component.translatable("message.cbc_gc.medical_analyzer.donor",report.getString("Donor"),report.getString("Immune")));
        if(report.contains("CollectedAtMillis",Tag.TAG_LONG))
            out.add(Component.translatable("message.cbc_gc.medical_analyzer.collected",formatDate(report.getLong("CollectedAtMillis"))));
        var strains=report.getList("Strains",Tag.TAG_COMPOUND);
        if(strains.isEmpty())out.add(Component.translatable("message.cbc_gc.medical_analyzer.none"));
        for(int i=0;i<Math.min(8,strains.size());i++) {
            var entry=strains.getCompound(i);
            if(!entry.hasUUID("Genome"))continue;
            if(entry.contains("GenomeType",Tag.TAG_STRING))
                out.add(Component.translatable("message.cbc_gc.medical_analyzer.genome_type",entry.getString("GenomeType")));
            Component protection=entry.contains("Protection",Tag.TAG_INT)?Component.literal(entry.getInt("Protection")+"%")
                    :Component.translatable("message.cbc_gc.medical_analyzer.unknown");
            out.add(Component.translatable("message.cbc_gc.medical_analyzer.result",entry.getUUID("Genome").toString(),protection));
            if(entry.contains("Innate",Tag.TAG_INT))
                out.add(Component.translatable("lab.cbc_gc.innate",innateCode(report),entry.getInt("Innate")));
        }
        return List.copyOf(out);
    }
    public static ItemStack create(CbcGcBloodSample blood,CbcGcImmuneData.BloodAnalysis analysis) {
        var tag=new CompoundTag();tag.putUUID("Snapshot",blood.snapshotId().orElseThrow());tag.putString("Donor",blood.donorName());
        tag.putString("Immune",String.join(" ",analysis.immuneCode().stream().map(CbcGcImmuneCodes::pairName).toList()));
        if(analysis.collectedAtMillis()>0)tag.putLong("CollectedAtMillis",analysis.collectedAtMillis());
        var entries=new ListTag();
        for(var strain:analysis.strains()) {
            var entry=new CompoundTag();entry.putUUID("Genome",strain.genome());
            strain.genomeType().ifPresent(value->entry.putString("GenomeType",value));
            strain.innatePercent().ifPresent(value->entry.putInt("Innate",value));
            strain.protectionPercent().ifPresent(value->entry.putInt("Protection",value));entries.add(entry);
        }
        tag.put("Strains",entries);
        var paper=new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA,paper,root->root.put(KEY,tag));
        paper.set(DataComponents.CUSTOM_NAME,Component.translatable("item.cbc_gc.medical_report"));
        paper.set(DataComponents.LORE,new ItemLore(lines(tag)));
        paper.set(DataComponents.MAX_STACK_SIZE,1);
        return paper;
    }
    /** UTC is stable across servers and clients; 0 means the original time was not recorded. */
    public static String formatDate(long millis) {
        if(millis<=0)return "";
        try {
            return java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm 'UTC'",java.util.Locale.ROOT)
                    .withZone(java.time.ZoneOffset.UTC).format(java.time.Instant.ofEpochMilli(millis));
        } catch(java.time.DateTimeException ignored) {return "";}
    }
    public static void clear(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA,stack,root->root.remove(KEY));
    }
    private CbcGcMedicalReport() { }
}
