package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = CbcGcMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CbcGcBioWorkbenchClient {

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(CbcGcModMenus.BLOOD_ANALYZER.get(),CbcGcBloodAnalyzerScreen::new);
        event.register(CbcGcModMenus.MEDICAL_ANALYZER.get(),CbcGcMedicalAnalyzerScreen::new);
        event.register(CbcGcModMenus.REFERENCE_STATION.get(),CbcGcReferenceStationScreen::new);
        event.register(CbcGcModMenus.MOLECULAR_ANALYZER.get(),CbcGcMolecularAnalyzerScreen::new);
        event.register(CbcGcModMenus.LAB_JOURNAL.get(),CbcGcLabJournalScreen::new);
        event.register(CbcGcModMenus.BIO_WORKBENCH.get(), CbcGcBioWorkbenchScreen::new);
    }

    private CbcGcBioWorkbenchClient() {
    }
}
