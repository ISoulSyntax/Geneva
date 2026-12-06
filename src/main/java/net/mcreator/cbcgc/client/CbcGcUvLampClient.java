package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.*;

/** Loaded client lamps only; maintains spatial sound without any look-at effects. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcUvLampClient {
    private static final Set<CbcGcUvLampBlockEntity> LAMPS=Collections.newSetFromMap(new IdentityHashMap<>());
    public static java.util.List<CbcGcUvLampBlockEntity> lamps() { return java.util.List.copyOf(LAMPS); }
    public static void register(CbcGcUvLampBlockEntity lamp) { LAMPS.add(lamp); }
    public static void unregister(CbcGcUvLampBlockEntity lamp) { LAMPS.remove(lamp);CbcGcUvLampSound.remove(lamp);CbcGcUvSurfaceLight.remove(lamp); }
    public static boolean running(CbcGcUvLampBlockEntity lamp,long now) {
        return lamp.getLevel()==Minecraft.getInstance().level && lamp.active(now) && lamp.getBlockState().getValue(CbcGcUvLampBlock.LIT);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();if(mc.isPaused())return;
        long now=System.currentTimeMillis();
        for(var lamp:List.copyOf(LAMPS)) {
            if(lamp.isRemoved() || lamp.getLevel()!=mc.level)unregister(lamp);
            else CbcGcUvLampSound.update(lamp,now);
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        for(var lamp:List.copyOf(LAMPS))if(lamp.getLevel()==event.getLevel())unregister(lamp);
    }
    private CbcGcUvLampClient() { }
}
