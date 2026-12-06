package net.mcreator.cbcgc.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;

/** Client-only preferences keyed by account; no data is sent to the server. */
public final class CbcGcBioWorkbenchPreferences {
    public enum Theme { CRIMSON, ARCTIC }
    public record Effects(int intensity,boolean animated,boolean fewerParticles,boolean performance) {
        public Effects { intensity=Math.max(0,Math.min(100,intensity)); }
        public static Effects defaults(){return new Effects(100,true,false,false);}
    }
    private final Path directory;

    public CbcGcBioWorkbenchPreferences(Path directory) { this.directory=directory; }

    private Path file(UUID player) { return directory.resolve(player.toString()+".properties"); }

    public Theme load(UUID player) {
        Properties values=new Properties();
        try(var in=Files.newInputStream(file(player))) {
            values.load(in);
            return Theme.valueOf(values.getProperty("theme","CRIMSON"));
        } catch(IOException | IllegalArgumentException ex) {
            return Theme.CRIMSON;
        }
    }

    public boolean save(UUID player,Theme theme) {
        Properties values=new Properties();
        // Keep settings added by later versions instead of replacing the file.
        try(var in=Files.newInputStream(file(player))) { values.load(in); }
        catch(IOException ignored) { }
        values.setProperty("theme",theme.name());
        try {
            Files.createDirectories(directory);
            try(var out=Files.newOutputStream(file(player))) { values.store(out,"CBC GC workbench client settings"); }
            return true;
        } catch(IOException ex) { return false; }
    }

    public Effects loadEffects(UUID player) {
        Properties values=new Properties();
        try(var in=Files.newInputStream(file(player))) {
            values.load(in);
            int intensity=Integer.parseInt(values.getProperty("intensity","100"));
            return new Effects(intensity,Boolean.parseBoolean(values.getProperty("animated","true")),
                    Boolean.parseBoolean(values.getProperty("fewerParticles","false")),
                    Boolean.parseBoolean(values.getProperty("performance","false")));
        } catch(IOException | IllegalArgumentException ex) {
            return Effects.defaults();
        }
    }

    public boolean saveEffects(UUID player,Effects effects) {
        Properties values=new Properties();
        try(var in=Files.newInputStream(file(player))) {values.load(in);}
        catch(IOException ignored) { }
        values.setProperty("intensity",Integer.toString(effects.intensity()));
        values.setProperty("animated",Boolean.toString(effects.animated()));
        values.setProperty("fewerParticles",Boolean.toString(effects.fewerParticles()));
        values.setProperty("performance",Boolean.toString(effects.performance()));
        try {
            Files.createDirectories(directory);
            try(var out=Files.newOutputStream(file(player))) {values.store(out,"CBC GC workbench client settings");}
            return true;
        } catch(IOException ex) {return false;}
    }
}
