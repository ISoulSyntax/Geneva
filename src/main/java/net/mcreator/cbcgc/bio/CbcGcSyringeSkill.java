package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.network.CbcGcSyringeSkillPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Personal handling skill, never research/unlocks and never a module loot modifier. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcSyringeSkill {
    public static final String COUNT="cbc_gc_syringe_mob_draws";
    private static final int[] THRESHOLDS={0,20,40,80,160,320};
    public static int count(Player player) { return Math.max(0,player.getPersistentData().getInt(COUNT)); }
    public static int level(int count) {
        for(int i=THRESHOLDS.length-1;i>0;i--) if(count>=THRESHOLDS[i]) return i;
        return 0;
    }
    public static int nextThreshold(int count) {
        int level=level(count); return level==5?320:THRESHOLDS[level+1];
    }
    public static int damageChance(int count) { return CbcGcBioConfig.syringeDamageChance(level(count)); }
    public static boolean shouldDamage(int count,RandomSource random) { return random.nextInt(100)<damageChance(count); }
    public static void completed(Player collector,LivingEntity donor) {
        if(collector.level().isClientSide || !(donor instanceof Mob)) return;
        int old=count(collector);
        collector.getPersistentData().putInt(COUNT,old==Integer.MAX_VALUE?old:old+1);
        sync(collector);
    }
    private static void sync(Player player) {
        if(player instanceof ServerPlayer server) PacketDistributor.sendToPlayer(server,new CbcGcSyringeSkillPayload(count(player)));
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        event.getEntity().getPersistentData().putInt(COUNT,Math.max(count(event.getOriginal()),count(event.getEntity())));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { sync(event.getEntity()); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { sync(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { sync(event.getEntity()); }
    private CbcGcSyringeSkill() { }
}
