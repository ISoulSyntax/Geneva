package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CbcGcModMenus {

    public static final DeferredRegister<MenuType<?>> REGISTRY =
            DeferredRegister.create(Registries.MENU, CbcGcMod.MODID);
    public static final DeferredHolder<MenuType<?>,MenuType<net.mcreator.cbcgc.menu.CbcGcMolecularAnalyzerMenu>> MOLECULAR_ANALYZER=
            REGISTRY.register("molecular_analyzer",()->IMenuTypeExtension.create(net.mcreator.cbcgc.menu.CbcGcMolecularAnalyzerMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<net.mcreator.cbcgc.menu.CbcGcImmuneStationMenu>> IMMUNE_STATION=
            REGISTRY.register("immune_station",()->IMenuTypeExtension.create(net.mcreator.cbcgc.menu.CbcGcImmuneStationMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<net.mcreator.cbcgc.menu.CbcGcReferenceStationMenu>> REFERENCE_STATION=
            REGISTRY.register("reference_station",()->IMenuTypeExtension.create(net.mcreator.cbcgc.menu.CbcGcReferenceStationMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<net.mcreator.cbcgc.menu.CbcGcBloodAnalyzerMenu>> BLOOD_ANALYZER =
            REGISTRY.register("blood_analyzer",()->IMenuTypeExtension.create(net.mcreator.cbcgc.menu.CbcGcBloodAnalyzerMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<net.mcreator.cbcgc.menu.CbcGcMedicalAnalyzerMenu>> MEDICAL_ANALYZER =
            REGISTRY.register("medical_analyzer",()->IMenuTypeExtension.create(net.mcreator.cbcgc.menu.CbcGcMedicalAnalyzerMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<net.mcreator.cbcgc.menu.CbcGcLabJournalMenu>> LAB_JOURNAL =
            REGISTRY.register("lab_journal",()->IMenuTypeExtension.create(net.mcreator.cbcgc.menu.CbcGcLabJournalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CbcGcBioWorkbenchMenu>> BIO_WORKBENCH =
            REGISTRY.register("bio_workbench",
                    () -> IMenuTypeExtension.create(CbcGcBioWorkbenchMenu::new));

    private CbcGcModMenus() {
    }
}
