package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Limits belong to the donor, not the collector/item. Stored in persistent entity data. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcBloodSampling {
    public static final int PLAYER_COOLDOWN=5*60*20;
    public static final String MOB_SAMPLED="cbc_gc_blood_collected";
    public static final String PLAYER_NEXT_DRAW="cbc_gc_next_player_blood_draw";
    public static final String LEGACY_NEXT_DRAW="cbc_gc_next_blood_draw";
    public static boolean mobSampled(LivingEntity donor) {
        var tag=donor.getPersistentData();
        // A sample already collected before the rule change still counts as that mob's one sample.
        return !(donor instanceof Player) && (tag.getBoolean(MOB_SAMPLED) || tag.contains(LEGACY_NEXT_DRAW));
    }
    public static long nextPlayerDraw(Player donor) {
        var tag=donor.getPersistentData();
        if(tag.contains(PLAYER_NEXT_DRAW)) return tag.getLong(PLAYER_NEXT_DRAW);
        // Migrate the old three-second timestamp to a full five-minute donor cooldown.
        return tag.contains(LEGACY_NEXT_DRAW) ? tag.getLong(LEGACY_NEXT_DRAW)+PLAYER_COOLDOWN-60 : 0;
    }
    public static void mark(LivingEntity donor) {
        if(donor instanceof Player) donor.getPersistentData().putLong(PLAYER_NEXT_DRAW,donor.level().getGameTime()+PLAYER_COOLDOWN);
        else donor.getPersistentData().putBoolean(MOB_SAMPLED,true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void clone(PlayerEvent.Clone event) {
        long next=nextPlayerDraw(event.getOriginal());
        if(next>0) event.getEntity().getPersistentData().putLong(PLAYER_NEXT_DRAW,
                Math.max(next,nextPlayerDraw(event.getEntity())));
    }
    private CbcGcBloodSampling() { }
}
