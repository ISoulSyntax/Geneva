package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.bio.CbcGcOrganEffectRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrganEffectRulesTest {
    @Test void thresholdsAndRecoveryHysteresisDoNotFlicker() {
        assertEquals(0,CbcGcOrganEffectRules.tier(.75,0));assertEquals(1,CbcGcOrganEffectRules.tier(.749,0));
        assertEquals(1,CbcGcOrganEffectRules.tier(.5,0));assertEquals(2,CbcGcOrganEffectRules.tier(.499,0));
        assertEquals(2,CbcGcOrganEffectRules.tier(.25,0));assertEquals(3,CbcGcOrganEffectRules.tier(.249,0));
        assertEquals(1,CbcGcOrganEffectRules.tier(.76,1));assertEquals(0,CbcGcOrganEffectRules.tier(.77,1));
        assertEquals(3,CbcGcOrganEffectRules.tier(.26,3));assertEquals(2,CbcGcOrganEffectRules.tier(.27,3));
        assertEquals(0,CbcGcOrganEffectRules.tier(1,3));
    }
    @Test void everyApprovedSprintDurationExhaustsAtItsExactTick() {
        int[] seconds={10,6,2};
        for(int tier=1;tier<=3;tier++) {
            double value=1;boolean locked=false;
            for(int i=1;i<=seconds[tier-1]*20;i++) {
                var next=CbcGcOrganEffectRules.stamina(value,locked,tier,true,1);value=next.value();locked=next.locked();
                if(i<seconds[tier-1]*20)assertFalse(locked);
            }
            assertTrue(locked);assertEquals(0,value);
        }
    }
    @Test void lockedSprintRegeneratesAndUnlocksAtAgreedThresholds() {
        int[] ticks={30,70,112};
        for(int tier=1;tier<=3;tier++) {
            double value=0;boolean locked=true;
            for(int i=1;i<=ticks[tier-1];i++) {
                var state=CbcGcOrganEffectRules.stamina(value,locked,tier,true,1);
                value=state.value();locked=state.locked();
                if(i<ticks[tier-1])assertTrue(locked);
            }
            assertFalse(locked);assertEquals(CbcGcOrganEffectRules.unlockAt(tier),value,1e-10);
        }
    }
    @Test void restUsesApprovedRecoveryTimesAndHealthyHasNoStaminaLimit() {
        int[] rest={6,10,14};
        for(int tier=1;tier<=3;tier++) {
            double value=0;boolean locked=true;
            for(int i=0;i<rest[tier-1]*20;i++) {
                var next=CbcGcOrganEffectRules.stamina(value,locked,tier,false,1);value=next.value();locked=next.locked();
            }
            assertEquals(1,value,1e-10);assertFalse(locked);
        }
        assertEquals(new CbcGcOrganEffectRules.Stamina(1,false),CbcGcOrganEffectRules.stamina(0,true,0,true,20));
    }
    @Test void recoveryDelayAndWalkingPenaltyAreCarriedBetweenTicks() {
        for(int tier=1;tier<=3;tier++) {
            var state=CbcGcOrganEffectRules.stamina(.5,false,0,tier,true,false,false,1);
            double spent=state.value();assertEquals(10,state.delayTicks());
            for(int i=0;i<10;i++)state=CbcGcOrganEffectRules.stamina(state.value(),state.locked(),state.delayTicks(),tier,false,true,false,1);
            assertEquals(spent,state.value(),1e-12);
            state=CbcGcOrganEffectRules.stamina(state.value(),state.locked(),state.delayTicks(),tier,false,true,false,20);
            assertEquals(spent+1.0/(2*CbcGcOrganEffectRules.restSeconds(tier)),state.value(),1e-12);
        }
    }
    @Test void jumpsImmediatelyDrainAndRestartDelayEvenWhenExhausted() {
        for(int tier=1;tier<=3;tier++) {
            var jump=CbcGcOrganEffectRules.stamina(1,false,0,tier,false,false,true,0);
            assertEquals(1-CbcGcOrganEffectRules.jumpCost(tier),jump.value(),1e-12);assertEquals(10,jump.delayTicks());
            jump=CbcGcOrganEffectRules.stamina(.01,false,0,tier,false,false,true,0);
            assertEquals(0,jump.value());assertTrue(jump.locked());assertEquals(10,jump.delayTicks());
        }
    }
    @Test void nutritionRemaindersAreNotLostAndCannotBeBankedAtFullFood() {
        double remainder=0;int whole=0;
        for(int i=0;i<10;i++){var meal=CbcGcOrganEffectRules.meal(1,.9,remainder,false);remainder=meal.remainder();whole+=meal.nutrition();}
        assertEquals(9,whole);assertEquals(0,remainder,1e-9);
        assertEquals(0,CbcGcOrganEffectRules.meal(1,.5,.5,true).remainder());
    }
    @Test void presetsCoverEveryConsequenceAndRejectUntrustedValues() {
        for(int i=0;i<=3;i++)assertEquals(i,CbcGcOrganEffectRules.tier(CbcGcOrganEffectRules.preset(i).function(),0));
        assertEquals(0,CbcGcOrganEffectRules.preset(4).function());
        assertThrows(IllegalArgumentException.class,()->CbcGcOrganEffectRules.preset(-1));
        assertThrows(IllegalArgumentException.class,()->CbcGcOrganEffectRules.preset(5));
    }
    @Test void agreedHealthFoodAndInertiaValuesStayStable() {
        assertEquals(.9,CbcGcOrganEffectRules.healthMultiplier(1));assertEquals(.7,CbcGcOrganEffectRules.healthMultiplier(2));assertEquals(.5,CbcGcOrganEffectRules.healthMultiplier(3));
        assertEquals(.8,CbcGcOrganEffectRules.regeneration(1));assertEquals(.5,CbcGcOrganEffectRules.regeneration(2));assertEquals(.25,CbcGcOrganEffectRules.regeneration(3));
        assertEquals(.9,CbcGcOrganEffectRules.nutrition(1));assertEquals(.75,CbcGcOrganEffectRules.nutrition(2));assertEquals(.5,CbcGcOrganEffectRules.nutrition(3));
        assertEquals(.1,CbcGcOrganEffectRules.inertiaSeconds(1));assertEquals(.25,CbcGcOrganEffectRules.inertiaSeconds(2));assertEquals(.45,CbcGcOrganEffectRules.inertiaSeconds(3));
    }
}
