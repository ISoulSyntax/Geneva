package net.mcreator.cbcgc.client.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;

/** Client-side, per-player and per-workbench visual positions; never item state. */
public final class UiWorkspacePositions {
    private final Path file;

    public UiWorkspacePositions(Path directory,String identity) {
        try {
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            file=directory.resolve(HexFormat.of().formatHex(hash)+".properties");
        } catch(NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public void load(List<String> ids,double[] x,double[] y) {
        Properties p=new Properties();
        try(var in=Files.newInputStream(file)) { p.load(in); }
        catch(IOException | IllegalArgumentException ex) { return; }
        for(int i=0;i<ids.size() && i<x.length && i<y.length;i++) {
            try {
                double px=Double.parseDouble(p.getProperty(ids.get(i)+".x","NaN"));
                double py=Double.parseDouble(p.getProperty(ids.get(i)+".y","NaN"));
                if(Double.isFinite(px) && Double.isFinite(py)) {
                    x[i]=Math.max(298,Math.min(624,px));
                    y[i]=Math.max(86,Math.min(348,py));
                }
            } catch(NumberFormatException ignored) { }
        }
    }

    public boolean save(List<String> ids,double[] x,double[] y) {
        Properties p=new Properties();
        for(int i=0;i<ids.size() && i<x.length && i<y.length;i++) {
            if(!Double.isFinite(x[i]) || !Double.isFinite(y[i]))continue;
            p.setProperty(ids.get(i)+".x",Double.toString(x[i]));
            p.setProperty(ids.get(i)+".y",Double.toString(y[i]));
        }
        try {
            Files.createDirectories(file.getParent());
            try(var out=Files.newOutputStream(file)) {p.store(out,"Workbench visual positions");}
            return true;
        } catch(IOException ex) {return false;}
    }
    public String loadConnections() {
        var path=file.resolveSibling(file.getFileName()+".links");
        try {
            return Files.size(path)<=65536?Files.readString(path,StandardCharsets.UTF_8):"";
        } catch(IOException ex){return "";}
    }
    public boolean saveConnections(String state) {
        if(state.length()>65536)return false;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file.resolveSibling(file.getFileName()+".links"),state,StandardCharsets.UTF_8);
            return true;
        } catch(IOException ex){return false;}
    }
}
