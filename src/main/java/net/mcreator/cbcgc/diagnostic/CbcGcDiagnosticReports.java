package net.mcreator.cbcgc.diagnostic;

import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.mcreator.cbcgc.bio.CbcGcMedicalReport;

/** World-signed public observations. Blank forms contain no concealed sound/reflex result. */
public final class CbcGcDiagnosticReports extends SavedData {
    public static boolean blankPaper(ItemStack stack) {
        return stack.is(Items.PAPER) && !stack.has(DataComponents.CUSTOM_DATA);
    }
    private final byte[] secret;
    public CbcGcDiagnosticReports(){secret=new byte[32];new java.security.SecureRandom().nextBytes(secret);}
    private CbcGcDiagnosticReports(byte[] secret){this.secret=secret.clone();}
    public static CbcGcDiagnosticReports get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CbcGcDiagnosticReports::new,CbcGcDiagnosticReports::load),"cbc_gc_diagnostic_reports");
    }
    public static CbcGcDiagnosticReports load(CompoundTag tag,HolderLookup.Provider provider) {
        byte[] key=tag.getByteArray("Key");return key.length==32?new CbcGcDiagnosticReports(key):new CbcGcDiagnosticReports();
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){tag.putByteArray("Key",secret);return tag;}
    private String signature(CompoundTag r) {
        try {
            var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));
            String text=r.getUUID("Snapshot")+"|"+r.getInt("Kind")+"|"+r.getUUID("Patient")+"|"+r.getUUID("Examiner")
                    +"|"+r.getString("Donor").length()+":"+r.getString("Donor")
                    +"|"+r.getString("ExaminerName").length()+":"+r.getString("ExaminerName")
                    +"|"+r.getLong("WorldTime")+"|"+r.getInt("Temperature");
            if(r.contains("ExaminedAtMillis"))text+="|RealTime|"+r.getLong("ExaminedAtMillis");
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.GeneralSecurityException error){throw new IllegalStateException(error);}
    }
    public CompoundTag issue(ServerPlayer patient,ServerPlayer examiner,int kind,int temperature) {
        return issue(patient.getUUID(),patient.getGameProfile().getName(),examiner.getUUID(),examiner.getGameProfile().getName(),
                kind,temperature,patient.serverLevel().getServer().overworld().getDayTime());
    }
    public CompoundTag issue(UUID patient,String name,UUID examiner,String examinerName,int kind,int temperature,long time) {
        var r=new CompoundTag();r.putBoolean("Diagnostic",true);r.putUUID("Snapshot",UUID.randomUUID());
        r.putUUID("Patient",patient);r.putString("Donor",name);r.putUUID("Examiner",examiner);r.putString("ExaminerName",examinerName);
        r.putInt("Kind",kind);r.putInt("Temperature",temperature);r.putLong("WorldTime",Math.max(0,time));
        r.putLong("ExaminedAtMillis",System.currentTimeMillis());
        r.putString("Signature",signature(r));setDirty();return r;
    }
    public boolean valid(CompoundTag r) {
        if(!isDiagnostic(r) || !validDatedKeys(r,Set.of("Diagnostic","Snapshot","Patient","Donor","Examiner","ExaminerName",
                "Kind","Temperature","WorldTime","Signature"),"ExaminedAtMillis") || !r.hasUUID("Snapshot") || !r.hasUUID("Patient") || !r.hasUUID("Examiner")
                || !DiagnosticRules.validKind(r.getInt("Kind")) || r.getLong("WorldTime")<0
                || r.getString("Donor").length()>64 || r.getString("ExaminerName").length()>64
                || r.getString("Signature").length()!=64)return false;
        int t=r.getInt("Temperature");
        if(r.getInt("Kind")==0?(t<320 || t>450):t!=0)return false;
        return java.security.MessageDigest.isEqual(signature(r).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                r.getString("Signature").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
    public static boolean isDiagnostic(CompoundTag r){return r.getBoolean("Diagnostic");}
    private String rapidSignature(CompoundTag r) {
        try {
            var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));
            String text="RapidTest|"+r.getUUID("Snapshot")+"|"+r.getUUID("Specimen")+"|"+r.getUUID("Patient")
                    +"|"+r.getUUID("Examiner")+"|"+r.getUUID("Target")+"|"+r.getBoolean("Detected")
                    +"|"+r.getLong("WorldTime")+"|"+r.getString("Donor").length()+":"+r.getString("Donor");
            if(r.contains("CollectedAtMillis"))text+="|RealTimes|"+r.getLong("CollectedAtMillis")+"|"+r.getLong("AnalyzedAtMillis");
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.GeneralSecurityException error){throw new IllegalStateException(error);}
    }
    public CompoundTag issueRapid(net.mcreator.cbcgc.bio.CbcGcBloodSample blood,ServerPlayer examiner,UUID target,boolean detected) {
        var r=new CompoundTag();r.putBoolean("RapidTest",true);r.putUUID("Snapshot",UUID.randomUUID());
        r.putUUID("Specimen",blood.snapshotId().orElseThrow());r.putUUID("Patient",blood.donor());r.putString("Donor",blood.donorName());
        r.putUUID("Examiner",examiner.getUUID());r.putUUID("Target",target);r.putBoolean("Detected",detected);
        r.putLong("WorldTime",Math.max(0,examiner.server.overworld().getDayTime()));
        r.putLong("CollectedAtMillis",net.mcreator.cbcgc.bio.CbcGcImmuneData.get(examiner.server.overworld())
                .analyze(blood).orElseThrow().collectedAtMillis());
        r.putLong("AnalyzedAtMillis",System.currentTimeMillis());
        r.putString("Signature",rapidSignature(r));setDirty();return r;
    }
    public boolean validRapid(CompoundTag r) {
        if(!CbcGcRapidTests.isReport(r) || !validDatedKeys(r,Set.of("RapidTest","Snapshot","Specimen","Patient","Donor",
                "Examiner","Target","Detected","WorldTime","Signature"),"CollectedAtMillis","AnalyzedAtMillis") || !r.hasUUID("Snapshot") || !r.hasUUID("Specimen")
                || !r.hasUUID("Patient") || !r.hasUUID("Examiner") || !r.hasUUID("Target")
                || r.getString("Donor").length()>256 || r.getLong("WorldTime")<0 || r.getString("Signature").length()!=64)return false;
        return java.security.MessageDigest.isEqual(rapidSignature(r).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                r.getString("Signature").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
    private String molecularSignature(CompoundTag r) {
        try {
            var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));
            String text="Molecular|"+r.getUUID("Snapshot")+"|"+r.getUUID("Specimen")+"|"+r.getUUID("Patient")
                    +"|"+r.getUUID("Examiner")+"|"+r.getUUID("Target")+"|"+r.getInt("Units")
                    +"|"+r.getLong("CollectedWorldTime")+"|"+r.getLong("WorldTime")
                    +"|"+r.getString("Donor").length()+":"+r.getString("Donor");
            if(r.contains("CollectedAtMillis"))text+="|RealTimes|"+r.getLong("CollectedAtMillis")+"|"+r.getLong("AnalyzedAtMillis");
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.GeneralSecurityException error){throw new IllegalStateException(error);}
    }
    public CompoundTag issueMolecular(net.mcreator.cbcgc.bio.CbcGcBloodSample blood,ServerPlayer examiner,UUID reference,int units,long collected) {
        if(units<0 || units>MolecularLoadRules.MAX_UNITS || collected<0)throw new IllegalArgumentException("Invalid molecular result");
        var r=new CompoundTag();r.putBoolean("Molecular",true);r.putUUID("Snapshot",UUID.randomUUID());
        r.putUUID("Specimen",blood.snapshotId().orElseThrow());r.putUUID("Patient",blood.donor());r.putString("Donor",blood.donorName());
        r.putUUID("Examiner",examiner.getUUID());r.putUUID("Target",reference);r.putInt("Units",units);
        r.putLong("CollectedWorldTime",collected);r.putLong("WorldTime",Math.max(0,examiner.server.overworld().getDayTime()));
        r.putLong("CollectedAtMillis",net.mcreator.cbcgc.bio.CbcGcImmuneData.get(examiner.server.overworld())
                .analyze(blood).orElseThrow().collectedAtMillis());
        r.putLong("AnalyzedAtMillis",System.currentTimeMillis());
        r.putString("Signature",molecularSignature(r));setDirty();return r;
    }
    public boolean validMolecular(CompoundTag r) {
        var keys=new java.util.HashSet<>(Set.of("Molecular","Snapshot","Specimen","Patient","Donor",
                "Examiner","Target","Units","CollectedWorldTime","WorldTime","Signature"));
        if(r.contains("CollectedAtMillis") || r.contains("AnalyzedAtMillis")) {
            keys.add("CollectedAtMillis");keys.add("AnalyzedAtMillis");
            if(!r.contains("CollectedAtMillis",net.minecraft.nbt.Tag.TAG_LONG)
                    || !r.contains("AnalyzedAtMillis",net.minecraft.nbt.Tag.TAG_LONG)
                    || r.getLong("CollectedAtMillis")<0 || r.getLong("AnalyzedAtMillis")<=0)return false;
        }
        if(!CbcGcMolecularAnalysis.isReport(r) || !r.getAllKeys().equals(keys)
                || !r.hasUUID("Snapshot") || !r.hasUUID("Specimen") || !r.hasUUID("Patient") || !r.hasUUID("Examiner") || !r.hasUUID("Target")
                || !r.contains("Units",net.minecraft.nbt.Tag.TAG_INT) || r.getInt("Units")<0 || r.getInt("Units")>MolecularLoadRules.MAX_UNITS
                || r.getString("Donor").length()>256 || r.getLong("CollectedWorldTime")<0
                || r.getLong("WorldTime")<0 || r.getString("Signature").length()!=64)return false;
        return java.security.MessageDigest.isEqual(molecularSignature(r).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                r.getString("Signature").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
    public static String kindKey(int kind){return switch(kind){case 0->"thermometer";case 1->"stethoscope";default->"hammer";};}
    /** Accept original signed forms, or the complete signed real-time extension; never partial extensions. */
    private static boolean validDatedKeys(CompoundTag r,Set<String> original,String... dates) {
        var keys=new HashSet<>(original);
        if(Arrays.stream(dates).anyMatch(r::contains)) {
            for(String date:dates) {
                if(!r.contains(date,net.minecraft.nbt.Tag.TAG_LONG) || r.getLong(date)<0
                        || (!date.equals("CollectedAtMillis") && r.getLong(date)==0))return false;
                keys.add(date);
            }
        }
        return r.getAllKeys().equals(keys);
    }
    public static String date(CompoundTag r,String key) {
        String date=CbcGcMedicalReport.formatDate(r.getLong(key));
        return date.isEmpty()?Component.translatable("screen.cbc_gc.journal.date_unknown").getString():date;
    }
    public static String temperature(int tenths){return String.format(java.util.Locale.ROOT,"%.1f °C",tenths/10.0);}
    public static List<Component> lines(CompoundTag r) {
        var lines=new ArrayList<Component>();
        lines.add(Component.translatable("diagnostic.cbc_gc."+kindKey(r.getInt("Kind"))));
        lines.add(Component.translatable("diagnostic.cbc_gc.patient",r.getString("Donor")));
        lines.add(Component.translatable("diagnostic.cbc_gc.examiner",r.getString("ExaminerName")));
        lines.add(Component.translatable("diagnostic.cbc_gc.time",date(r,"ExaminedAtMillis")));
        if(r.getInt("Kind")==0)lines.add(Component.literal(temperature(r.getInt("Temperature"))));
        else for(int i=0;i<4;i++)lines.add(Component.translatable("diagnostic.cbc_gc."+kindKey(r.getInt("Kind"))+".option"+i));
        return List.copyOf(lines);
    }
    public static ItemStack paper(CompoundTag report) {
        var paper=new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA,paper,root->root.put(CbcGcMedicalReport.KEY,report.copy()));
        paper.set(DataComponents.CUSTOM_NAME,Component.translatable("diagnostic.cbc_gc.report"));
        paper.set(DataComponents.LORE,new ItemLore(CbcGcMolecularAnalysis.isReport(report)?CbcGcMolecularAnalysis.lines(report)
                :CbcGcRapidTests.isReport(report)?CbcGcRapidTests.lines(report):lines(report)));
        paper.set(DataComponents.MAX_STACK_SIZE,1);return paper;
    }
}
