package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;

/** Cancellable damage capped before health loss, with a final pre-death safeguard. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcBloodDrawDamage {
    public static final float DAMAGE=3F,MIN_HEALTH=1F;
    private static DamageSource source(Player collector,LivingEntity donor,ServerLevel world) {
        var type=world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CbcGcDamageTypes.BLOOD_DRAW);
        return donor==collector ? new DamageSource(type) : new DamageSource(type,collector);
    }
    /** Painless sampling is still cancellable and must not bypass donor immunity or incoming-damage protection. */
    public static boolean painlessAllowed(Player collector,LivingEntity donor) {
        if(!(donor.level() instanceof ServerLevel world)) return false;
        var source=source(collector,donor,world);
        if(donor.isInvulnerableTo(source)) return false;
        var check=new LivingIncomingDamageEvent(donor,new net.neoforged.neoforge.common.damagesource.DamageContainer(source,0));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(check);
        // Only query cancellation: no hurt(), knockback, armor wear, absorption or hurt-timer side effects.
        return !check.isCanceled();
    }
    /** Creative players are intentionally valid blood donors without attempting damage. */
    public static boolean creativeDonorAllowed(LivingEntity donor) {
        return donor instanceof Player player && player.isCreative() && player.isAlive() && !player.isSpectator();
    }
    public static boolean apply(Player collector,Entity hit,LivingEntity donor) {
        if(!(donor.level() instanceof ServerLevel world) || donor.getHealth()<=MIN_HEALTH) return false;
        float amount=Math.min(DAMAGE,donor.getHealth()-MIN_HEALTH);
        float before=donor.getHealth()+donor.getAbsorptionAmount();
        // Self-sampling is not PvP. Keep creative/spawn/invulnerability checks in hurt().
        return hit.hurt(source(collector,donor,world),amount) && donor.isAlive() && donor.getHealth()+donor.getAbsorptionAmount()<before;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void nonlethal(LivingDamageEvent.Pre event) {
        if(event.getSource().is(CbcGcDamageTypes.BLOOD_DRAW)) {
            float cap=Math.min(DAMAGE,Math.max(0,event.getEntity().getHealth()-MIN_HEALTH));
            float damage=event.getNewDamage();
            event.setNewDamage(Float.isFinite(damage) ? Math.max(0,Math.min(damage,cap)) : cap);
        }
    }
    /** Final safety if another listener changes damage after the normal clamp. Never affects other damage types. */
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void preventDeath(LivingDeathEvent event) {
        if(event.getSource().is(CbcGcDamageTypes.BLOOD_DRAW)) {
            event.setCanceled(true);
            if(event.getEntity().getHealth()<MIN_HEALTH) event.getEntity().setHealth(MIN_HEALTH);
        }
    }
    private CbcGcBloodDrawDamage() { }
}
