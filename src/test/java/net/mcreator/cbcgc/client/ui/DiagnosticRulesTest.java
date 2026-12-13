package net.mcreator.cbcgc.client.ui;
import net.mcreator.cbcgc.diagnostic.*;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiagnosticRulesTest {
    @Test void listeningObservationsCombineWithoutDisclosingADiagnosis() {
        assertEquals(0,DiagnosticRules.breathingObservation(0,0));
        assertEquals(1,DiagnosticRules.breathingObservation(1,0));
        assertEquals(2,DiagnosticRules.breathingObservation(0,1));
        assertEquals(3,DiagnosticRules.breathingObservation(5,3));
        assertEquals(6,DiagnosticRules.breathingObservation(0,4));
        assertEquals(7,DiagnosticRules.breathingObservation(1,5));
    }
    @Test void listeningFadeIsBoundedMonotonicAndSymmetric() {
        assertEquals(0,DiagnosticRules.listeningGain(-10));
        assertEquals(1,DiagnosticRules.listeningGain(100));
        float previous=0;
        for(int tick=0;tick<=8;tick++) {
            float gain=DiagnosticRules.listeningGain(tick);
            assertTrue(gain>=previous && gain<=1);
            assertEquals(1,gain+DiagnosticRules.listeningGain(8-tick),.00001);
            previous=gain;
        }
    }
    @Test void walkingIsSafeButSprintJumpAndClimbBreakAnUnseatedThermometer() {
        assertFalse(DiagnosticRules.breaksThermometer(false,false,false,false));
        assertTrue(DiagnosticRules.breaksThermometer(false,true,false,false));
        assertTrue(DiagnosticRules.breaksThermometer(false,false,true,false));
        assertTrue(DiagnosticRules.breaksThermometer(false,false,false,true));
    }
    @Test void modSeatsAreAllowedEvenWhenTheVehicleIsMoving() {
        assertFalse(DiagnosticRules.breaksThermometer(true,true,true,true));
    }
    @Test void worldClockHasWorldDayAndMinecraftTimeNotWallClock() {
        assertEquals("1 · 06:00",DiagnosticRules.worldTime(0));
        assertEquals("1 · 12:00",DiagnosticRules.worldTime(6000));
        assertEquals("1 · 00:00",DiagnosticRules.worldTime(18000));
        assertEquals("2 · 06:00",DiagnosticRules.worldTime(24000));
    }
    @Test void temperatureApproachesFeverAndThenReturnsWithoutDependingOnPathogenLoad() {
        double t=36.6;
        for(int i=0;i<20;i++)t=DiagnosticRules.approachTemperature(t,39);
        assertTrue(t>38 && t<39);
        for(int i=0;i<100;i++)t=DiagnosticRules.approachTemperature(t,36.6);
        assertEquals(36.6,t,.01);
    }
    @Test void reportSignatureDetectsPatientTimeAndTemperatureTampering() {
        var storage=new CbcGcDiagnosticReports();
        var r=storage.issue(UUID.randomUUID(),"patient",UUID.randomUUID(),"doctor",0,386,2000);
        assertTrue(storage.valid(r));
        var changed=r.copy();changed.putInt("Temperature",366);assertFalse(storage.valid(changed));
        changed=r.copy();changed.putString("Donor","someone_else");assertFalse(storage.valid(changed));
        changed=r.copy();changed.putLong("WorldTime",9000);assertFalse(storage.valid(changed));
    }
    @Test void blankFormsContainNoHiddenObservationOrAutomaticCheckboxes() {
        var storage=new CbcGcDiagnosticReports();
        for(int kind=1;kind<=2;kind++) {
            var r=storage.issue(UUID.randomUUID(),"patient",UUID.randomUUID(),"doctor",kind,0,2000);
            assertTrue(storage.valid(r));
            assertFalse(r.contains("Observation"));assertFalse(r.contains("Modules"));assertFalse(r.contains("Checked"));
            var injected=r.copy();injected.putInt("Observation",3);assertFalse(storage.valid(injected));
        }
    }
    @Test void savedSigningKeySurvivesRestartButDifferentWorldCannotValidateReport() {
        var storage=new CbcGcDiagnosticReports();
        var r=storage.issue(UUID.randomUUID(),"patient",UUID.randomUUID(),"doctor",1,0,2000);
        var loaded=CbcGcDiagnosticReports.load(storage.save(new CompoundTag(),null),null);
        assertTrue(loaded.valid(r));
        assertFalse(new CbcGcDiagnosticReports().valid(r));
    }
}
