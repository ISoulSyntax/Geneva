package net.mcreator.cbcgc.client;

import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.SimpleCTBehaviour;
import com.simibubi.create.foundation.model.ModelSwapper;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Create's native all-face connected texture model, isolated from server classloading. */
public final class CbcGcCasingClient {
    private static final CTSpriteShiftEntry ALUMINUM = CTSpriteShifter.getCT(
            AllCTTypes.OMNIDIRECTIONAL,
            ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "block/aluminum_casing"),
            ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "block/aluminum_casing_connected"));

    public static void register(IEventBus bus) {
        // Initialize the sprite shift before atlas stitching, not at model-bake time.
        bus.addListener(CbcGcCasingClient::models);
    }

    private static void models(ModelEvent.ModifyBakingResult event) {
        ModelSwapper.swapModels(event.getModels(),
                ModelSwapper.getAllBlockStateModelLocations(CbcGcModBlocks.ALUMINUM_CASING.get()),
                model -> new CTModel(model, new SimpleCTBehaviour(ALUMINUM)));
    }

    private CbcGcCasingClient() {}
}
