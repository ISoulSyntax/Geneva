package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.mcreator.cbcgc.menu.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = CbcGcMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CbcGcBioWorkbenchClient {

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(CbcGcModMenus.BLOOD_ANALYZER.get(),CbcGcLabScreen<CbcGcBloodAnalyzerMenu>::new);
        event.register(CbcGcModMenus.MEDICAL_ANALYZER.get(),CbcGcLabScreen<CbcGcMedicalAnalyzerMenu>::new);
        event.register(CbcGcModMenus.REFERENCE_STATION.get(),CbcGcLabScreen<CbcGcReferenceStationMenu>::new);
        event.register(CbcGcModMenus.IMMUNE_STATION.get(),CbcGcImmuneStationScreen::new);
        event.register(CbcGcModMenus.MOLECULAR_ANALYZER.get(),CbcGcLabScreen<CbcGcMolecularAnalyzerMenu>::new);
        event.register(CbcGcModMenus.LAB_JOURNAL.get(),CbcGcLabJournalScreen::new);
        event.register(CbcGcModMenus.BIO_WORKBENCH.get(), CbcGcBioWorkbenchScreen::new);
    }

    private CbcGcBioWorkbenchClient() {
    }
}
