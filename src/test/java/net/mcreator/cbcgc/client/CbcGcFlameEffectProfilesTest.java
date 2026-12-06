package net.mcreator.cbcgc.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;
import static net.mcreator.cbcgc.client.CbcGcFlameEffectProfiles.Mode;

class CbcGcFlameEffectProfilesTest {
    @TempDir Path directory;
    @Test void unseenPackDoesNotSelectVanillaOrCreateFile() throws IOException {
        Path file=directory.resolve("profiles.json");
        var profiles=new CbcGcFlameEffectProfiles(file); profiles.load();
        assertNull(profiles.get("iris:Hysteria.zip")); assertFalse(Files.exists(file));
    }
    @Test void confirmationSurvivesRestartAndIsPerPack() throws IOException {
        Path file=directory.resolve("profiles.json");
        var profiles=new CbcGcFlameEffectProfiles(file);
        profiles.confirm("iris:Hysteria.zip",Mode.CUSTOM);
        profiles.confirm("iris:SEUS.zip",Mode.CUSTOM_NO_HEAT);
        profiles.confirm("minecraft:no_shaderpack",Mode.VANILLA);
        var reloaded=new CbcGcFlameEffectProfiles(file); reloaded.load();
        assertEquals(Mode.CUSTOM,reloaded.get("iris:Hysteria.zip"));
        assertEquals(Mode.CUSTOM_NO_HEAT,reloaded.get("iris:SEUS.zip"));
        assertEquals(Mode.VANILLA,reloaded.get("minecraft:no_shaderpack"));
        assertNull(reloaded.get("iris:Complementary.zip"));
    }
    @Test void repeatingTestUpdatesOnlyChosenPack() throws IOException {
        var profiles=new CbcGcFlameEffectProfiles(directory.resolve("profiles.json"));
        profiles.confirm("a",Mode.VANILLA); profiles.confirm("b",Mode.CUSTOM);
        profiles.confirm("a",Mode.CUSTOM_NO_HEAT);
        assertEquals(Mode.CUSTOM_NO_HEAT,profiles.get("a")); assertEquals(Mode.CUSTOM,profiles.get("b"));
    }
    @Test void unknownEntriesDoNotBecomeConfirmedOrHideValidChoices() throws IOException {
        Path file=directory.resolve("profiles.json");
        Files.writeString(file,"{\"profiles\":{\"a\":\"CUSTOM\",\"b\":\"NEW_MODE\",\"c\":null}}");
        var profiles=new CbcGcFlameEffectProfiles(file); profiles.load();
        assertEquals(Mode.CUSTOM,profiles.get("a")); assertNull(profiles.get("b")); assertNull(profiles.get("c"));
    }
    @Test void failedSaveDoesNotMarkProfileConfirmed() throws IOException {
        Path file=directory.resolve("profiles.json");
        Files.createDirectory(file.resolveSibling("profiles.json.tmp"));
        Files.writeString(file.resolveSibling("profiles.json.tmp/occupied"),"keep");
        var profiles=new CbcGcFlameEffectProfiles(file);
        assertThrows(IOException.class,()->profiles.confirm("iris:test",Mode.CUSTOM));
        assertNull(profiles.get("iris:test")); assertFalse(Files.exists(file));
    }
}
