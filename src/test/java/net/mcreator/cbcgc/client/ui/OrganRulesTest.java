package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.bio.CbcGcOrganRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrganRulesTest {
    private static CbcGcOrganRules.State run(CbcGcOrganRules.State state,CbcGcOrganRules.Pressure pressure,long millis) {
        while(millis>0){long step=Math.min(1000,millis);state=CbcGcOrganRules.step(state,pressure,step);millis-=step;}return state;
    }
    @Test void healthyHostRemainsHealthyWithoutExposure() {
        var state=run(CbcGcOrganRules.State.HEALTHY,CbcGcOrganRules.Pressure.NONE,60_000);
        assertTrue(state.healthy());assertEquals(1,state.function());
    }
    @Test void functionAndDamageAreDifferentValues() {
        var state=new CbcGcOrganRules.State(.2,.3);assertEquals(.56,state.function(),1e-12);
    }
    @Test void ordinaryFunctionalPressureNeverCreatesDamage() {
        var state=run(CbcGcOrganRules.State.HEALTHY,new CbcGcOrganRules.Pressure(.2,0),2*60*60_000);
        assertEquals(.2,state.disruption(),1e-12);assertEquals(0,state.damage());assertEquals(.8,state.function(),1e-12);
    }
    @Test void disruptionRisesGraduallyRatherThanImmediately() {
        var state=run(CbcGcOrganRules.State.HEALTHY,new CbcGcOrganRules.Pressure(1,0),10*60_000);
        assertEquals(.5,state.disruption(),1e-10);
    }
    @Test void temporaryDisruptionRecoversInTenMinutesAtMost() {
        var state=run(new CbcGcOrganRules.State(1,0),CbcGcOrganRules.Pressure.NONE,10*60_000+1000);
        assertTrue(state.healthy());
    }
    @Test void damagingPressureBuildsOnlySlowReversibleInjury() {
        var state=run(CbcGcOrganRules.State.HEALTHY,new CbcGcOrganRules.Pressure(1,1),60*60_000);
        assertEquals(1.0/6,state.damage(),1e-10);
        assertTrue(state.disruption()>.99);
    }
    @Test void everySevereInjuryCanFullyRecoverWithoutMedication() {
        var state=run(new CbcGcOrganRules.State(1,1),CbcGcOrganRules.Pressure.NONE,CbcGcOrganRules.DAMAGE_RECOVERY+1000);
        assertTrue(state.healthy());assertEquals(1,state.function());
    }
    @Test void damageCanRecoverWhileMinorFunctionalPressureRemains() {
        var state=run(new CbcGcOrganRules.State(.2,.1),new CbcGcOrganRules.Pressure(.2,0),60*60_000);
        assertEquals(.2,state.disruption(),1e-12);assertTrue(state.damage()<.1);
    }
    @Test void zeroStepNeverAdvancesAnything() {
        var state=new CbcGcOrganRules.State(.4,.5);
        assertSame(state,CbcGcOrganRules.step(state,new CbcGcOrganRules.Pressure(1,1),0));
    }
    @Test void invalidNbtNumbersCannotBecomeValidStates() {
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-.1,1.1}) {
            assertThrows(IllegalArgumentException.class,()->new CbcGcOrganRules.State(invalid,0));
            assertThrows(IllegalArgumentException.class,()->new CbcGcOrganRules.State(0,invalid));
            assertThrows(IllegalArgumentException.class,()->new CbcGcOrganRules.Pressure(invalid,0));
        }
    }
    @Test void offlineSizedStepsAreRejectedAndFunctionIsBounded() {
        assertThrows(IllegalArgumentException.class,()->CbcGcOrganRules.step(CbcGcOrganRules.State.HEALTHY,CbcGcOrganRules.Pressure.NONE,60_000));
        assertThrows(IllegalArgumentException.class,()->CbcGcOrganRules.step(CbcGcOrganRules.State.HEALTHY,CbcGcOrganRules.Pressure.NONE,-1));
        assertEquals(0,new CbcGcOrganRules.State(1,1).function());
        var state=CbcGcOrganRules.step(new CbcGcOrganRules.State(1,1),new CbcGcOrganRules.Pressure(1,1),1000);
        assertTrue(state.disruption()<=1 && state.damage()<=1 && state.function()>=0);
    }
    @Test void organIdentityIsStableAndUnknownIdsDoNotAlias() {
        assertEquals(6,CbcGcOrganRules.System.values().length);
        for(var system:CbcGcOrganRules.System.values())assertSame(system,CbcGcOrganRules.System.find(system.id));
        assertNull(CbcGcOrganRules.System.find("unknown"));assertNull(CbcGcOrganRules.System.find("0"));
    }
}
