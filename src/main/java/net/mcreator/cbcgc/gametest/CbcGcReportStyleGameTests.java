package net.mcreator.cbcgc.gametest;

import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.diagnostic.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcReportStyleGameTests {
    @GameTest(template="empty")
    public static void allClinicalFormsUseSignedRealTimeAndStayManual(GameTestHelper h) {
        var store=CbcGcDiagnosticReports.get(h.getLevel());
        for(int kind=0;kind<3;kind++) {
            long before=System.currentTimeMillis();
            var report=store.issue(UUID.randomUUID(),"Patient",UUID.randomUUID(),"Examiner",kind,kind==0?367:0,6000);
            h.assertTrue(report.getLong("ExaminedAtMillis")>=before,"real server examination time recorded");
            h.assertTrue(store.valid(report),"new dated form valid");
            h.assertFalse(report.contains("Diagnosis") || report.contains("Selected") || report.contains("Reflex"),"no automatic clinical verdict");
            h.assertValueEqual(CbcGcDiagnosticReports.lines(report).size(),kind==0?5:8,"manual options retained");
            var changed=report.copy();changed.putLong("ExaminedAtMillis",1);
            h.assertFalse(store.valid(changed),"real examination time signed");
            changed=report.copy();changed.remove("ExaminedAtMillis");
            h.assertFalse(store.valid(changed),"cannot strip real time from new signature");
            changed=report.copy();changed.putString("ExaminedAtMillis","invalid");
            h.assertFalse(store.valid(changed),"timestamp type validated");
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void oldClinicalSignaturesRemainValidWithoutInventingDates(GameTestHelper h) {
        var store=CbcGcDiagnosticReports.get(h.getLevel());
        var report=store.issue(UUID.randomUUID(),"Patient",UUID.randomUUID(),"Examiner",2,0,6000);
        report.remove("ExaminedAtMillis");
        String old=report.getUUID("Snapshot")+"|"+report.getInt("Kind")+"|"+report.getUUID("Patient")+"|"+report.getUUID("Examiner")
                +"|"+report.getString("Donor").length()+":"+report.getString("Donor")
                +"|"+report.getString("ExaminerName").length()+":"+report.getString("ExaminerName")
                +"|"+report.getLong("WorldTime")+"|"+report.getInt("Temperature");
        signLegacy(h,store,report,old);
        h.assertTrue(store.valid(report),"original signature format accepted");
        h.assertTrue(net.mcreator.cbcgc.bio.CbcGcMedicalReport.formatDate(report.getLong("ExaminedAtMillis")).isEmpty(),
                "unknown real time not inferred from world ticks");
        report.putLong("ExaminedAtMillis",123);
        h.assertFalse(store.valid(report),"cannot attach invented timestamp to legacy signature");
        h.succeed();
    }
    static void signLegacy(GameTestHelper h,CbcGcDiagnosticReports store,CompoundTag report,String text) {
        try {
            var mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(store.save(new CompoundTag(),h.getLevel().registryAccess()).getByteArray("Key"),"HmacSHA256"));
            report.putString("Signature",HexFormat.of().formatHex(mac.doFinal(text.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        } catch(java.security.GeneralSecurityException error) {throw new IllegalStateException(error);}
    }
    private CbcGcReportStyleGameTests() {}
}
