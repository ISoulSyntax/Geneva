package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcFlameTestGateTest {
    @Test void firstEquipOnlyAndNoPromptMerelyForInventoryPresence() {
        var gate=new CbcGcFlameTestGate();
        assertFalse(gate.offer("pack",false,true,false));
        assertTrue(gate.offer("pack",true,true,false));
        assertFalse(gate.offer("pack",true,true,false));
    }
    @Test void laterWaitsForReequip() {
        var gate=new CbcGcFlameTestGate();
        assertTrue(gate.offer("pack",true,true,false));
        assertFalse(gate.offer("pack",true,false,false));
        assertFalse(gate.offer("pack",true,true,false));
        assertFalse(gate.offer("pack",false,true,false));
        assertTrue(gate.offer("pack",true,true,false));
    }
    @Test void confirmedPackNeverPromptsOnReequipOrReconnect() {
        var gate=new CbcGcFlameTestGate();
        assertFalse(gate.offer("pack",true,true,true));
        gate.reset(); assertFalse(gate.offer("pack",true,true,true));
    }
    @Test void anotherPackPromptsAndKnownPackDoesNot() {
        var gate=new CbcGcFlameTestGate();
        assertFalse(gate.offer("known",true,true,true));
        assertTrue(gate.offer("new",true,true,false));
        assertFalse(gate.offer("known",true,true,true));
    }
    @Test void inventoryAndOverlayDoNotConsumeFirstEquip() {
        var gate=new CbcGcFlameTestGate();
        assertFalse(gate.offer("pack",true,false,false));
        assertTrue(gate.offer("pack",true,true,false));
    }
    @Test void manualTestLaterDoesNotImmediatelyReopen() {
        var gate=new CbcGcFlameTestGate(); gate.consume("pack",true);
        assertFalse(gate.offer("pack",true,true,false));
    }
}
