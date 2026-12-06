package net.mcreator.cbcgc.client;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Pure persistence/policy, with no Minecraft client dependencies (also unit tested). */
public final class CbcGcFlameEffectProfiles {
    public enum Mode { CUSTOM, CUSTOM_NO_HEAT, VANILLA }
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private final Map<String,Mode> choices=new LinkedHashMap<>();
    public CbcGcFlameEffectProfiles(Path file) { this.file=file; }
    public void load() throws IOException {
        if(!Files.exists(file)) return;
        JsonObject root=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        var profiles=root.getAsJsonObject("profiles");
        Map<String,Mode> parsed=new LinkedHashMap<>();
        if(profiles!=null) for(var entry:profiles.entrySet()) {
            try { parsed.put(entry.getKey(),Mode.valueOf(entry.getValue().getAsString())); }
            catch(RuntimeException ignored) { /* Unknown future entry is unconfirmed. */ }
        }
        choices.clear(); choices.putAll(parsed);
    }
    public Mode get(String key) { return choices.get(key); }
    public void confirm(String key,Mode mode) throws IOException {
        if(key==null || key.isBlank() || mode==null) throw new IllegalArgumentException("Invalid effect profile");
        Map<String,Mode> next=new LinkedHashMap<>(choices); next.put(key,mode);
        JsonObject profiles=new JsonObject(); next.forEach((name,value)->profiles.addProperty(name,value.name()));
        JsonObject root=new JsonObject(); root.addProperty("version",1); root.add("profiles",profiles);
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temporary=file.resolveSibling(file.getFileName()+".tmp");
        Files.writeString(temporary,JSON.toJson(root)+"\n");
        try { Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
        catch(AtomicMoveNotSupportedException ignored) { Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING); }
        choices.clear(); choices.putAll(next);
    }
}
