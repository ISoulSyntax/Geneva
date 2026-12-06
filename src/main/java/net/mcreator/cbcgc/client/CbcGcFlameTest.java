package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlameClientConfig;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.*;
import static net.mcreator.cbcgc.client.CbcGcFlameEffectProfiles.Mode;

@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcFlameTest {
    private static CbcGcFlameEffectProfiles profiles;
    private static String key="minecraft:no_shaderpack";
    private static final CbcGcFlameTestGate gate=new CbcGcFlameTestGate();
    private static int poll;
    private static void initialize() {
        if(profiles!=null) return;
        profiles=new CbcGcFlameEffectProfiles(FMLPaths.CONFIGDIR.get().resolve("cbc_gc-flamethrower-profiles.json"));
        try { profiles.load(); }
        catch(Exception exception) { org.slf4j.LoggerFactory.getLogger(CbcGcFlameTest.class).warn("Cannot read flame effect profiles",exception); }
    }
    public static CbcGcFlameTestScreen active() {
        return Minecraft.getInstance().screen instanceof CbcGcFlameTestScreen screen ? screen : null;
    }
    public static boolean vanillaParticles() {
        var screen=active();
        if(screen!=null) return screen.mode()==Mode.VANILLA;
        initialize();
        var mode=profiles.get(key);
        return mode==Mode.VANILLA || mode==null && CbcGcFlameClientConfig.SHADER_VANILLA_PARTICLES.get()
                && CbcGcShaderCompat.shaderPackActive();
    }
    public static boolean heatEnabled() {
        var screen=active();
        if(screen!=null) return screen.mode()==Mode.CUSTOM;
        initialize();
        var mode=profiles.get(key);
        return CbcGcFlameClientConfig.HEAT_DISTORTION.get() && mode!=Mode.CUSTOM_NO_HEAT && mode!=Mode.VANILLA;
    }
    public static boolean confirm(String profile,Mode mode) {
        initialize();
        try { profiles.confirm(profile,mode); return true; }
        catch(Exception exception) { org.slf4j.LoggerFactory.getLogger(CbcGcFlameTest.class).warn("Cannot save flame effect profile",exception); return false; }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) { gate.reset(); poll=0; return; }
        initialize();
        if(poll--<=0) {
            String current=CbcGcShaderCompat.profileKey();
            if(!current.equals(key)) CbcGcFlameHeat.retry();
            key=current;
            poll=20;
        }
        boolean holding=mc.player.getMainHandItem().is(CbcGcModItems.FLAMETHROWER.get());
        var screen=active();
        if(screen!=null && !screen.profile().equals(key)) { screen.onClose(); return; }
        // Do not consume the equip edge behind an inventory/menu. Offer once it closes.
        boolean ready=mc.screen==null && mc.getOverlay()==null && mc.player.isAlive() && !mc.player.isSpectator();
        if(gate.offer(key,holding,ready,profiles.get(key)!=null)) open();
    }
    private static void open() {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null) return;
        key=CbcGcShaderCompat.profileKey();
        CbcGcFlameHeat.retry();
        gate.consume(key,mc.player.getMainHandItem().is(CbcGcModItems.FLAMETHROWER.get()));
        if(mc.player.isUsingItem() && mc.gameMode!=null) mc.gameMode.releaseUsingItem(mc.player);
        mc.options.keyUse.setDown(false);
        mc.setScreen(new CbcGcFlameTestScreen(key));
    }
    @SubscribeEvent public static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("cbc_gc_flame_test").executes(context->{
            var mc=Minecraft.getInstance();
            if(mc.level==null || mc.player==null) return 0;
            // Opening from chat must wait until the chat screen closes.
            mc.tell(CbcGcFlameTest::open);
            return 1;
        }));
    }
    private CbcGcFlameTest() { }
}
