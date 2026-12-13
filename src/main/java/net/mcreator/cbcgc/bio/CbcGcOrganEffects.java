package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcOrganStatePayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-authoritative stamina, attributes, food and critical organ states. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcOrganEffects {
    public static final String KEY="cbc_gc_organ_effects",FOOD_REMAINDER="cbc_gc_organ_food_remainder";
    public static final ResourceLocation HEALTH_ID=ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_circulatory_health");
    public static final ResourceLocation SLOW_ID=ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_exhaustion_slowdown");
    private static final ResourceLocation LIVER_ID=ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_liver_mining");
    private static final ResourceLocation KIDNEY_ID=ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_kidney_mobility");
    public static int tier(LivingEntity host,CbcGcOrganRules.System system) {
        return Math.max(0,Math.min(3,host.getPersistentData().getCompound(KEY).getInt(system.id)));
    }
    public static boolean sprintBlocked(LivingEntity host) {
        return tier(host,CbcGcOrganRules.System.RESPIRATORY)>0 && host.getPersistentData().getCompound(KEY).getBoolean("Locked");
    }
    public static double stamina(LivingEntity host) {
        var data=host.getPersistentData().getCompound(KEY);
        return data.contains("Stamina") && Double.isFinite(data.getDouble("Stamina"))?CbcGcOrganRules.clamp(data.getDouble("Stamina")):1;
    }
    public static void apply(LivingEntity host,int ticks,boolean sync) {
        if(!(host.level() instanceof ServerLevel level) || !level.getServer().isSameThread() || !host.isAlive())return;
        var data=host.getPersistentData().getCompound(KEY);
        var organs=CbcGcOrgans.load(host.getPersistentData().getCompound(CbcGcOrgans.KEY));
        boolean changed=false,affected=false;
        for(var system:CbcGcOrganRules.System.values()) {
            int previous=tier(host,system),next=CbcGcOrganEffectRules.tier(organs.getOrDefault(system,CbcGcOrganRules.State.HEALTHY).function(),previous);
            changed|=previous!=next;affected|=next>0;data.putInt(system.id,next);
        }
        int breathing=data.getInt("respiratory");
        boolean moving=host.getDeltaMovement().horizontalDistanceSqr()>1e-6
                || data.contains("LastX") && Math.pow(host.getX()-data.getDouble("LastX"),2)+Math.pow(host.getZ()-data.getDouble("LastZ"),2)>1e-6;
        var step=CbcGcOrganEffectRules.stamina(stamina(host),data.getBoolean("Locked"),data.getInt("RecoveryDelay"),breathing,
                host.isSprinting() && !host.isPassenger() && (!(host instanceof Player player) || !player.getAbilities().flying),moving,false,ticks);
        changed|=data.getBoolean("Locked")!=step.locked();
        data.putDouble("Stamina",step.value());data.putBoolean("Locked",step.locked());data.putInt("RecoveryDelay",step.delayTicks());
        if(ticks>0){data.putDouble("LastX",host.getX());data.putDouble("LastZ",host.getZ());}
        if(affected)host.getPersistentData().put(KEY,data);else host.getPersistentData().remove(KEY);
        if(step.locked())host.setSprinting(false);
        applyHealth(host,data.getInt("circulatory"));
        applySlowdown(host,step.locked()?breathing:0);
        if(host instanceof Player)modifier(host.getAttribute(Attributes.BLOCK_BREAK_SPEED),LIVER_ID,
                CbcGcOrganEffectRules.miningSpeed(data.getInt("liver"))-1);
        modifier(host.getAttribute(Attributes.MOVEMENT_SPEED),KIDNEY_ID,
                CbcGcOrganEffectRules.movementSpeed(data.getInt("kidneys"))-1);
        CbcGcOrganCrises.tick(host,ticks);
        if(host instanceof ServerPlayer player && (sync || changed || player.tickCount%20==0))send(player);
    }
    public static void jump(LivingEntity host) {
        if(!(host.level() instanceof ServerLevel) || !host.isAlive())return;
        int tier=tier(host,CbcGcOrganRules.System.RESPIRATORY);if(tier==0)return;
        var data=host.getPersistentData().getCompound(KEY);
        var step=CbcGcOrganEffectRules.stamina(stamina(host),sprintBlocked(host),data.getInt("RecoveryDelay"),tier,false,false,true,0);
        data.putDouble("Stamina",step.value());data.putBoolean("Locked",step.locked());data.putInt("RecoveryDelay",step.delayTicks());
        host.getPersistentData().put(KEY,data);if(step.locked())host.setSprinting(false);
        applySlowdown(host,step.locked()?tier:0);if(host instanceof ServerPlayer player)send(player);
    }
    public static void applySlowdown(LivingEntity host,int tier) {
        var attribute=host.getAttribute(Attributes.MOVEMENT_SPEED);if(attribute==null)return;
        double slow=CbcGcOrganEffectRules.exhaustionSlowdown(tier),other=0;
        var effect=host.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        if(effect!=null)other=Math.min(1,.15*(effect.getAmplifier()+1));
        double amount=slow<=other?0:(1-slow)/Math.max(.01,1-other)-1;
        modifier(attribute,SLOW_ID,amount);
    }
    private static void modifier(AttributeInstance attribute,ResourceLocation id,double amount) {
        if(attribute==null)return;
        var previous=attribute.getModifier(id);
        if(amount==0){if(previous!=null)attribute.removeModifier(id);}
        else if(previous==null || Math.abs(previous.amount()-amount)>1e-9) {
            attribute.removeModifier(id);
            attribute.addTransientModifier(new AttributeModifier(id,amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
    public static void applyHealth(LivingEntity host,int tier) {
        var attribute=host.getAttribute(Attributes.MAX_HEALTH);if(attribute==null)return;
        modifier(attribute,HEALTH_ID,CbcGcOrganEffectRules.healthMultiplier(tier)-1);
        // This is a maximum clamp, not a damage event. Never heal the host when the maximum returns.
        if(host.getHealth()>host.getMaxHealth())host.setHealth(host.getMaxHealth());
    }
    public static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,new CbcGcOrganStatePayload(tier(player,CbcGcOrganRules.System.RESPIRATORY),
                tier(player,CbcGcOrganRules.System.NERVOUS),tier(player,CbcGcOrganRules.System.CIRCULATORY),
                tier(player,CbcGcOrganRules.System.DIGESTIVE),stamina(player),sprintBlocked(player),
                player.getPersistentData().getCompound(KEY).getInt("RecoveryDelay")));
    }
    /** Redirects only natural food regeneration; potions, healing items and other mods' direct healing are untouched. */
    public static float regeneration(Player player,float amount) {
        if(player.level().isClientSide)return amount;
        return (float)(amount*regenerationFactor(player));
    }
    private static double regenerationFactor(LivingEntity host) {
        if(CbcGcOrganCrises.active(host,CbcGcOrganRules.System.LIVER)
                || CbcGcOrganCrises.active(host,CbcGcOrganRules.System.KIDNEYS))return 0;
        return CbcGcOrganEffectRules.regeneration(tier(host,CbcGcOrganRules.System.CIRCULATORY))
                *CbcGcOrganEffectRules.kidneyRegeneration(tier(host,CbcGcOrganRules.System.KIDNEYS));
    }
    /** Used by the actual Player.eat path; other food/item effects, statistics and containers remain vanilla. */
    public static void eat(Player player,FoodData food,FoodProperties properties) {
        if(player.level().isClientSide){food.eat(properties);return;}
        double multiplier=CbcGcOrganEffectRules.nutrition(tier(player,CbcGcOrganRules.System.DIGESTIVE));
        double remainder=player.getPersistentData().getDouble(FOOD_REMAINDER);
        if(multiplier==1 && remainder==0){food.eat(properties);return;}
        var meal=CbcGcOrganEffectRules.meal(properties.nutrition(),multiplier,remainder,food.getFoodLevel()>=20);
        int next=Math.min(20,food.getFoodLevel()+meal.nutrition());food.setFoodLevel(next);
        food.setSaturation(Math.min(next,food.getSaturationLevel()+(float)(properties.saturation()*multiplier)));
        double fraction=next>=20?0:meal.remainder();
        if(fraction>1e-9)player.getPersistentData().putDouble(FOOD_REMAINDER,fraction);
        else player.getPersistentData().remove(FOOD_REMAINDER);
    }
    public static CompoundTag snapshot(LivingEntity host) {
        var data=host.getPersistentData().getCompound(KEY).copy();
        data.putDouble("Stamina",stamina(host));data.putBoolean("Locked",sprintBlocked(host));
        data.putDouble("MaxHealthMultiplier",CbcGcOrganEffectRules.healthMultiplier(tier(host,CbcGcOrganRules.System.CIRCULATORY)));
        data.putDouble("Regeneration",regenerationFactor(host));
        int liver=tier(host,CbcGcOrganRules.System.LIVER),kidneys=tier(host,CbcGcOrganRules.System.KIDNEYS);
        data.putDouble("TraumaBleed",CbcGcOrganEffectRules.traumaBleedChance(liver));
        data.putDouble("MiningSpeed",host instanceof Player?CbcGcOrganEffectRules.miningSpeed(liver):1);
        data.putDouble("MovementSpeed",CbcGcOrganEffectRules.movementSpeed(kidneys));
        data.putDouble("Nutrition",CbcGcOrganEffectRules.nutrition(tier(host,CbcGcOrganRules.System.DIGESTIVE)));
        data.putDouble("InertiaSeconds",CbcGcOrganEffectRules.inertiaSeconds(tier(host,CbcGcOrganRules.System.NERVOUS)));
        data.putInt("SprintSeconds",CbcGcOrganEffectRules.sprintSeconds(tier(host,CbcGcOrganRules.System.RESPIRATORY)));
        data.putInt("RestSeconds",CbcGcOrganEffectRules.restSeconds(tier(host,CbcGcOrganRules.System.RESPIRATORY)));
        data.putDouble("JumpCost",CbcGcOrganEffectRules.jumpCost(tier(host,CbcGcOrganRules.System.RESPIRATORY)));
        data.putDouble("UnlockAt",CbcGcOrganEffectRules.unlockAt(tier(host,CbcGcOrganRules.System.RESPIRATORY)));
        data.putDouble("Slowdown",sprintBlocked(host)?CbcGcOrganEffectRules.exhaustionSlowdown(tier(host,CbcGcOrganRules.System.RESPIRATORY)):0);
        data.put("Crises",CbcGcOrganCrises.snapshot(host));
        return data;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity host) || !(host.level() instanceof ServerLevel))return;
        if(host instanceof ServerPlayer || host.getPersistentData().contains(CbcGcOrgans.KEY)
                || host.getPersistentData().contains(KEY) || host.getPersistentData().contains(CbcGcOrganCrises.KEY))apply(host,1,false);
    }
    @SubscribeEvent public static void jumped(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent event){jump(event.getEntity());}
    private CbcGcOrganEffects() {}
}
