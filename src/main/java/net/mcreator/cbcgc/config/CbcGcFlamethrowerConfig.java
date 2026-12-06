package net.mcreator.cbcgc.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;

/** Сервер определяет сетевой режим и боевые параметры; локальные настройки клиента не дают урон. */
public final class CbcGcFlamethrowerConfig {
    private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue EXTENDED=B.comment("Validated client aim samples and authoritative curved server stream")
            .define("extendedPackets",true);
    private static final ModConfigSpec.IntValue RATE=B.comment("Maximum client aim packets per second, independent of FPS")
            .defineInRange("aimPacketsPerSecond",40,20,80);
    private static final ModConfigSpec.IntValue SEGMENTS=B.comment("Server curved stream collision segments; higher costs more CPU")
            .defineInRange("flowSegments",8,2,16);
    private static final ModConfigSpec.DoubleValue DAMAGE=B.comment("Direct jet damage in health points (2 points = 1 heart)")
            .defineInRange("directDamage",3D,0D,100D);
    private static final ModConfigSpec.IntValue INTERVAL=B.comment("Ticks between direct jet damage hits per target")
            .defineInRange("damageIntervalTicks",2,1,20);
    private static final ModConfigSpec.IntValue ARMOR=B.comment("Durability damage to each armor piece after a successful direct hit; 0 disables")
            .defineInRange("armorDamage",40,0,1000);
    private static final ModConfigSpec.BooleanValue CHAR_BLOCKS=B.comment("Sustained jet contact chars vanilla logs and planks; respects doFireTick and protection events")
            .define("charBlocks",true);
    private static final ModConfigSpec.IntValue CHAR_TICKS=B.comment("Direct contact ticks required to char timber; heat expires after 40 ticks without contact")
            .defineInRange("charContactTicks",20,1,200);
    private static final ModConfigSpec SPEC=B.build();
    public static boolean extended() { return EXTENDED.get(); }
    public static int rate() { return RATE.get(); }
    public static int segments() { return SEGMENTS.get(); }
    public static float damage() { return DAMAGE.get().floatValue(); }
    public static int interval() { return INTERVAL.get(); }
    public static int armorDamage() { return ARMOR.get(); }
    public static boolean charBlocks() { return CHAR_BLOCKS.get(); }
    public static int charContactTicks() { return CHAR_TICKS.get(); }
    public static void register(ModContainer container,net.neoforged.bus.api.IEventBus bus) {
        container.registerConfig(ModConfig.Type.COMMON,SPEC,"cbc_gc-flamethrower-common.toml");
        bus.addListener(CbcGcFlamethrowerConfig::reload);
    }
    private static void reload(ModConfigEvent.Reloading event) {
        if(event.getConfig().getSpec()!=SPEC) return;
        var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if(server!=null) server.execute(()->net.mcreator.cbcgc.weapon.CbcGcFlameServerFlow.syncAll(server));
    }
    public static void configure(String key,String raw,boolean persist) {
        ModConfigSpec.ConfigValue<?> changed;
        switch(key) {
            case "extendedPackets" -> { if(!raw.equals("true") && !raw.equals("false")) throw new IllegalArgumentException("true/false"); EXTENDED.set(Boolean.parseBoolean(raw)); changed=EXTENDED; }
            case "aimPacketsPerSecond" -> { int n=Integer.parseInt(raw); range(n,20,80); RATE.set(n); changed=RATE; }
            case "flowSegments" -> { int n=Integer.parseInt(raw); range(n,2,16); SEGMENTS.set(n); changed=SEGMENTS; }
            case "directDamage" -> { double n=Double.parseDouble(raw); if(!Double.isFinite(n) || n<0 || n>100) throw new IllegalArgumentException("0..100"); DAMAGE.set(n); changed=DAMAGE; }
            case "damageIntervalTicks" -> { int n=Integer.parseInt(raw); range(n,1,20); INTERVAL.set(n); changed=INTERVAL; }
            case "armorDamage" -> { int n=Integer.parseInt(raw); range(n,0,1000); ARMOR.set(n); changed=ARMOR; }
            case "charBlocks" -> { if(!raw.equals("true") && !raw.equals("false")) throw new IllegalArgumentException("true/false"); CHAR_BLOCKS.set(Boolean.parseBoolean(raw)); changed=CHAR_BLOCKS; }
            case "charContactTicks" -> { int n=Integer.parseInt(raw); range(n,1,200); CHAR_TICKS.set(n); changed=CHAR_TICKS; }
            default -> throw new IllegalArgumentException("Unknown flamethrower setting: "+key);
        }
        if(persist) changed.save();
    }
    private static void range(int n,int min,int max) { if(n<min || n>max) throw new IllegalArgumentException(min+".."+max); }
    private CbcGcFlamethrowerConfig() { }
}
