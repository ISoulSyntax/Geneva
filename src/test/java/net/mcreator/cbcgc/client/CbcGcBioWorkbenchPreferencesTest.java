package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcBioWorkbenchPreferencesTest {
    @TempDir Path directory;

    @Test void themesAreSeparatePerPlayer() {
        var preferences=new CbcGcBioWorkbenchPreferences(directory);
        var one=UUID.randomUUID();var two=UUID.randomUUID();
        assertEquals(CbcGcBioWorkbenchPreferences.Theme.CRIMSON,preferences.load(one));
        assertTrue(preferences.save(one,CbcGcBioWorkbenchPreferences.Theme.ARCTIC));
        assertEquals(CbcGcBioWorkbenchPreferences.Theme.ARCTIC,preferences.load(one));
        assertEquals(CbcGcBioWorkbenchPreferences.Theme.CRIMSON,preferences.load(two));
    }

    @Test void effectSettingsPreserveThemeAndSeparateAccounts() {
        var p=new CbcGcBioWorkbenchPreferences(directory);
        var one=UUID.randomUUID();var two=UUID.randomUUID();
        var effects=new CbcGcBioWorkbenchPreferences.Effects(50,false,true,true);
        assertTrue(p.save(one,CbcGcBioWorkbenchPreferences.Theme.ARCTIC));
        assertTrue(p.saveEffects(one,effects));
        assertEquals(effects,p.loadEffects(one));
        assertEquals(CbcGcBioWorkbenchPreferences.Theme.ARCTIC,p.load(one));
        assertEquals(CbcGcBioWorkbenchPreferences.Effects.defaults(),p.loadEffects(two));
        assertTrue(p.save(one,CbcGcBioWorkbenchPreferences.Theme.CRIMSON));
        assertEquals(effects,p.loadEffects(one));
    }
}
