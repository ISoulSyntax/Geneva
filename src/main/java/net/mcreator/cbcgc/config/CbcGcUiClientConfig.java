package net.mcreator.cbcgc.config;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.mcreator.cbcgc.client.UiDensityMode;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Account-scoped CLIENT configuration. Never transmitted to a server. */
public final class CbcGcUiClientConfig {
    public record Preferences(UiDensityMode density,String theme,boolean animated,
            int background,int decoration,int smoothness) {
        public static Preferences defaults(){return new Preferences(UiDensityMode.AUTO,"CRIMSON",true,100,100,100);}
    }
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> ACCOUNTS;
    static {
        var b=new ModConfigSpec.Builder();
        ACCOUNTS=b.comment("UUID|density|theme|animated|background intensity|decoration intensity|transition smoothness")
                .defineListAllowEmpty("accounts",List.of(),o->o instanceof String);
        SPEC=b.build();
    }
    public static void register(ModContainer container){container.registerConfig(ModConfig.Type.CLIENT,SPEC,"cbc_gc-ui-client.toml");}
    public static Preferences load(UUID id) {
        for(String row:ACCOUNTS.get())if(row.startsWith(id+"|")) {
            try {
                var v=row.split("\\|");
                return new Preferences(UiDensityMode.valueOf(v[1]),v[2].equals("ARCTIC")?"ARCTIC":"CRIMSON",
                        Boolean.parseBoolean(v[3]),percent(v[4]),percent(v[5]),percent(v[6]));
            } catch(RuntimeException ignored){return Preferences.defaults();}
        }
        return Preferences.defaults();
    }
    public static boolean hasAccount(UUID id){return ACCOUNTS.get().stream().anyMatch(row->row.startsWith(id+"|"));}
    private static int percent(String value){return Math.max(0,Math.min(100,Integer.parseInt(value)));}
    public static void save(UUID id,Preferences p) {
        var rows=new ArrayList<String>(ACCOUNTS.get());
        rows.removeIf(row->row.startsWith(id+"|"));
        rows.add(id+"|"+p.density()+"|"+p.theme()+"|"+p.animated()+"|"+p.background()+"|"+p.decoration()+"|"+p.smoothness());
        ACCOUNTS.set(rows);SPEC.save();
    }
    private CbcGcUiClientConfig(){ }
}
