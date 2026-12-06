package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** Do not class-load physics fixtures when the optional mods are absent. */
@EventBusSubscriber(modid=CbcGcMod.MODID,bus=EventBusSubscriber.Bus.MOD)
public final class CbcGcOptionalPhysicsGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent e) {
        if(ModList.get().isLoaded("sable"))for(var method:CbcGcSableBioGameTests.class.getDeclaredMethods()) {
            if(method.isAnnotationPresent(net.minecraft.gametest.framework.GameTest.class)
                    && (!method.getName().startsWith("aeronautics") || ModList.get().isLoaded("aeronautics")))e.register(method);
        }
        if(ModList.get().isLoaded("sable"))e.register(CbcGcSableChemicalGameTests.class);
    }
}
