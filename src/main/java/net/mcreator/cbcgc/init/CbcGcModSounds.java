package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CbcGcModSounds {

    public static final DeferredRegister<SoundEvent> REGISTRY =
            DeferredRegister.create(Registries.SOUND_EVENT, CbcGcMod.MODID);
    public static final DeferredHolder<SoundEvent,SoundEvent> UV_LAMP_HUM=REGISTRY.register("uv_lamp_hum",
            ()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,"uv_lamp_hum")));

    public static final DeferredHolder<SoundEvent,SoundEvent> SYMPTOM_COUGH=symptom("cough");
    public static final DeferredHolder<SoundEvent,SoundEvent> COUGH_FIRST=symptom("cough_first");
    public static final DeferredHolder<SoundEvent,SoundEvent> COUGH_LAST=symptom("cough_last");
    public static final DeferredHolder<SoundEvent,SoundEvent> SYMPTOM_HEADACHE=symptom("headache");
    public static final DeferredHolder<SoundEvent,SoundEvent> SYMPTOM_CHILLS=symptom("chills");
    public static final DeferredHolder<SoundEvent,SoundEvent> SYMPTOM_TINNITUS=symptom("tinnitus");
    public static final DeferredHolder<SoundEvent,SoundEvent> SYMPTOM_BREATHING=symptom("breathing");
    public static final DeferredHolder<SoundEvent,SoundEvent> SYMPTOM_VOMITING=symptom("vomiting");
    private static DeferredHolder<SoundEvent,SoundEvent> symptom(String name) {
        return REGISTRY.register("symptom_"+name,()->SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,"symptom_"+name)));
    }

    public static final DeferredHolder<SoundEvent,SoundEvent> FT_VALVE=flame("valve");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_IGNITE=flame("ignite");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_ROAR=flame("roar");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_STOP=flame("stop");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_EMPTY=flame("empty");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_OVERHEAT=flame("overheat");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_RELOAD=flame("reload");
    public static final DeferredHolder<SoundEvent,SoundEvent> FT_IMPACT=flame("impact");
    private static DeferredHolder<SoundEvent,SoundEvent> flame(String name) {
        return REGISTRY.register("flamethrower_"+name,()->SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,"flamethrower_"+name)));
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> BIO_WORKBENCH_CRAFTING =
            REGISTRY.register("bioworkbench_crafting", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "bioworkbench_crafting")));

    public static final DeferredHolder<SoundEvent, SoundEvent> BIO_WORKBENCH_COMPLETE =
            REGISTRY.register("bioworkbench_complete", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "bioworkbench_complete")));

    private CbcGcModSounds() {
    }
}
